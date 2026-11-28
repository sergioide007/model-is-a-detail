package com.codigosintetico.llmport.observability;

import static com.codigosintetico.llmport.support.Bank.CLOCK;
import static com.codigosintetico.llmport.support.Bank.ROSA;
import static com.codigosintetico.llmport.support.Bank.SHOP;
import static com.codigosintetico.llmport.support.Bank.pen;
import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import com.codigosintetico.llmport.screening.application.ScreeningService;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.shared.application.UnitOfWork;
import com.codigosintetico.llmport.shared.domain.ConcurrentModification;
import com.codigosintetico.llmport.support.Bank;
import com.codigosintetico.llmport.transfer.application.BatchLimits;
import com.codigosintetico.llmport.transfer.application.RequestTransfer;
import com.codigosintetico.llmport.transfer.application.ScreenReceivedTransfers;
import com.codigosintetico.llmport.transfer.application.SettleApprovedTransfers;
import com.codigosintetico.llmport.transfer.application.TransferService;
import com.codigosintetico.llmport.transfer.application.WorkLimits;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.infrastructure.idempotency.InMemoryIdempotencyStore;
import org.junit.jupiter.api.Test;

class JournalTest {

    private final Bank bank = new Bank(FakeScenario.CLEAR);
    private final RequestTransfer request =
            new RequestTransfer(bank.transfers, new InMemoryIdempotencyStore(), bank.accounts, bank.journal, CLOCK);
    private final ScreenReceivedTransfers screen =
            new ScreenReceivedTransfers(bank.transfers, bank.accounts, bank.screening, bank.journal, new WorkLimits(20, 1));

    @Test
    void obs1_everyBusinessFactOfALowTransferIsJournaledInTheOrderItHappened() {
        request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));
        screen.run();
        settleWith(Runnable::run);

        assertThat(bank.journal.events()).containsExactly(
                "transfer.received RECEIVED", "llm.charged FAST", "screening.decided CLEAR_ASSESSMENT",
                "transfer.screened APPROVED", "transfer.settlement SETTLED");
    }

    @Test
    void obs1_aRepeatedRequestIsJournaledAsReceivedAgain() {
        request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));
        request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));

        assertThat(bank.journal.events()).containsExactly("transfer.received RECEIVED", "transfer.received_again RECEIVED");
    }

    @Test
    void obs1_aRolledBackChunkIsJournaledAsSuchAndNoTransferAsSettled() {
        request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));
        screen.run();

        settleWith(_ -> {
            throw new ConcurrentModification("account " + ROSA);
        });

        assertThat(bank.journal.events()).contains("settlement.rolled_back 1")
                .noneMatch(event -> event.startsWith("transfer.settlement"));
    }

    @Test
    void obs1_aHumanReviewIsJournaledWithTheNameOfTheReviewer() {
        Transfer received = request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("15000")));
        screen.run();

        new TransferService(bank.transfers, bank.accounts, bank.journal).releaseAfterHumanReview(received.id(), "ana.torres");

        assertThat(bank.journal.events())
                .contains("screening.decided REVIEW_THRESHOLD", "transfer.reviewed APPROVED by ana.torres");
    }

    @Test
    void obs5_aSpentBudgetIsJournaledAsADenialAndTheTransferAsHeld() {
        bank.spendTheBudgetUpTo("20");
        request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));
        screen.run();

        assertThat(bank.journal.events())
                .contains("budget.denied FAST", "screening.decided NOT_ASSESSED", "transfer.screened HELD");
    }

    @Test
    void obs5_fromEightyPercentOfTheBudgetTheDowngradeIsJournaled() {
        bank.spendTheBudgetUpTo("16.50");
        request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("5000")));
        screen.run();

        assertThat(bank.journal.events()).contains("budget.downgraded BALANCED->FAST", "llm.charged FAST");
    }

    @Test
    void obs5_aScreeningThatCrashesIsJournaledAsAFailureBeforeTheHold() {
        ScreeningService broken = new ScreeningService(
                null, new ScreeningPolicy(pen("10000"), pen("1000")), bank.cases, bank.journal, CLOCK);
        request.handle(Bank.ownerOf(ROSA), "key-1", new TransferOrder(ROSA, SHOP, pen("500")));

        new ScreenReceivedTransfers(bank.transfers, bank.accounts, broken, bank.journal, new WorkLimits(20, 1)).run();

        assertThat(bank.journal.events())
                .containsSubsequence("transfer.screening_failed SCREENING", "transfer.screened HELD");
    }

    private void settleWith(UnitOfWork unitOfWork) {
        new SettleApprovedTransfers(bank.transfers, bank.accounts, unitOfWork, bank.journal, new BatchLimits(500, 50))
                .run();
    }
}
