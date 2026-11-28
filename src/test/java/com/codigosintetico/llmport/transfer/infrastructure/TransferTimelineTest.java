package com.codigosintetico.llmport.transfer.infrastructure;

import static com.codigosintetico.llmport.support.Bank.CLOCK;
import static com.codigosintetico.llmport.support.Bank.LUIS;
import static com.codigosintetico.llmport.support.Bank.ROSA;
import static com.codigosintetico.llmport.support.Bank.SHOP;
import static com.codigosintetico.llmport.support.Bank.ownerOf;
import static com.codigosintetico.llmport.support.Bank.pen;
import static com.codigosintetico.llmport.transfer.domain.TransferStatus.APPROVED;
import static com.codigosintetico.llmport.transfer.domain.TransferStatus.HELD;
import static com.codigosintetico.llmport.transfer.domain.TransferStatus.RECEIVED;
import static com.codigosintetico.llmport.transfer.domain.TransferStatus.REJECTED;
import static com.codigosintetico.llmport.transfer.domain.TransferStatus.SCREENING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import com.codigosintetico.llmport.shared.domain.NotFound;
import com.codigosintetico.llmport.support.Bank;
import com.codigosintetico.llmport.transfer.application.RequestTransfer;
import com.codigosintetico.llmport.transfer.application.ScreenReceivedTransfers;
import com.codigosintetico.llmport.transfer.application.TransferJournal;
import com.codigosintetico.llmport.transfer.application.TransferService;
import com.codigosintetico.llmport.transfer.application.WorkLimits;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.infrastructure.feed.LocalTransferFeed;
import com.codigosintetico.llmport.transfer.infrastructure.feed.PublishingTransferJournal;
import com.codigosintetico.llmport.transfer.infrastructure.idempotency.InMemoryIdempotencyStore;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class TransferTimelineTest {

    private static final Duration NEVER = Duration.ofHours(1);

    private final Bank bank = new Bank(FakeScenario.CLEAR);
    private final LocalTransferFeed feed = new LocalTransferFeed();
    private final TransferJournal journal = new PublishingTransferJournal(bank.journal, feed);
    private final RequestTransfer request =
            new RequestTransfer(bank.transfers, new InMemoryIdempotencyStore(), bank.accounts, journal, CLOCK);
    private final ScreenReceivedTransfers screen =
            new ScreenReceivedTransfers(bank.transfers, bank.accounts, bank.screening, journal, new WorkLimits(20, 4));
    private final TransferService transfers = new TransferService(bank.transfers, bank.accounts, journal);
    private final TransferTimeline timeline = timelineReconcilingEvery(NEVER, Duration.ofSeconds(5));

    @Test
    void str1_eachStatusIsPushedOnceInOrderAndTheStreamEndsAtAFinalStatus() {
        Transfer received = requestFromRosa("15000");

        StepVerifier.create(timeline.follow(ownerOf(ROSA), received.id()).map(Transfer::status))
                .expectNext(RECEIVED)
                .then(screen::run)
                .thenConsumeWhile(SCREENING::equals)
                .expectNext(HELD)
                .then(() -> transfers.rejectAfterHumanReview(received.id(), "ana.torres"))
                .expectNext(REJECTED)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void str1_followingStopsAfterTheMaximumDurationEvenIfNothingHappens() {
        TransferTimeline brief = timelineReconcilingEvery(NEVER, Duration.ofMillis(200));

        StepVerifier.create(brief.follow(ownerOf(ROSA), requestFromRosa("100").id()).map(Transfer::status))
                .expectNext(RECEIVED)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void str2_waitingForTheDecisionAnswersAsSoonAsScreeningDecides() {
        Transfer received = requestFromRosa("100");

        Duration took = StepVerifier.create(timeline.decision(ownerOf(ROSA), received.id(), Duration.ofSeconds(5)))
                .then(screen::run)
                .assertNext(decided -> assertThat(decided.status()).isEqualTo(APPROVED))
                .expectComplete()
                .verify(Duration.ofSeconds(5));

        assertThat(took).isLessThan(Duration.ofSeconds(4));
    }

    @Test
    void str2_whenTheWaitExpiresTheAnswerIsTheCurrentStatus() {
        Transfer received = requestFromRosa("100");

        StepVerifier.create(timeline.decision(ownerOf(ROSA), received.id(), Duration.ofMillis(150)).map(Transfer::status))
                .expectNext(RECEIVED)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void str2_noCallerCanWaitLongerThanTheConfiguredMaximum() {
        FollowLimits limits = new FollowLimits(NEVER, Duration.ofMinutes(2), Duration.ofSeconds(30));

        assertThat(limits.capped(Duration.ofHours(1))).isEqualTo(Duration.ofSeconds(30));
        assertThat(limits.capped(Duration.ofSeconds(3))).isEqualTo(Duration.ofSeconds(3));
    }

    @Test
    void str3_followingSomeoneElsesTransferFailsBeforeAnyEventIsSent() {
        Transfer rosas = requestFromRosa("100");

        assertThatThrownBy(() -> timeline.follow(ownerOf(LUIS), rosas.id())).isInstanceOf(NotFound.class);
        assertThatThrownBy(() -> timeline.decision(ownerOf(LUIS), rosas.id(), Duration.ofSeconds(1)))
                .isInstanceOf(NotFound.class);
    }

    @Test
    void str4_aChangeThatWasNeverPublishedIsHealedByReconciliation() {
        TransferService silent = new TransferService(bank.transfers, bank.accounts, bank.journal);
        TransferTimeline reconciling = new TransferTimeline(silent, feed,
                new FollowLimits(Duration.ofMillis(20), Duration.ofSeconds(5), Duration.ofSeconds(5)));
        Transfer received = requestFromRosa("15000");
        screen.run();

        StepVerifier.create(reconciling.follow(ownerOf(ROSA), received.id()).map(Transfer::status))
                .expectNext(HELD)
                .then(() -> silent.rejectAfterHumanReview(received.id(), "ana.torres"))
                .expectNext(REJECTED)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void str4_aStaleReadArrivingAfterAPushedChangeNeverMovesTheStatusBack() {
        Transfer received = requestFromRosa("15000");
        screen.run();
        Transfer held = transfers.find(received.id());

        StepVerifier.create(timeline.follow(ownerOf(ROSA), received.id()).map(Transfer::status))
                .expectNext(HELD)
                .then(() -> feed.publish(received))
                .then(() -> transfers.rejectAfterHumanReview(held.id(), "ana.torres"))
                .expectNext(REJECTED)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    private TransferTimeline timelineReconcilingEvery(Duration every, Duration maxDuration) {
        return new TransferTimeline(transfers, feed, new FollowLimits(every, maxDuration, Duration.ofSeconds(5)));
    }

    private Transfer requestFromRosa(String amount) {
        return request.handle(ownerOf(ROSA), "key-" + amount, new TransferOrder(ROSA, SHOP, pen(amount)));
    }
}
