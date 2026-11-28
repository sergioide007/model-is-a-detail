package com.codigosintetico.llmport.transfer.application;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.screening.application.ScreeningService;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningRequest;
import com.codigosintetico.llmport.shared.domain.ConcurrentModification;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.domain.TransferRepository;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Gatherers;

public final class ScreenReceivedTransfers {

    private static final Duration RECENT = Duration.ofHours(24);

    private final TransferRepository transfers;
    private final AccountService accounts;
    private final ScreeningService screening;
    private final TransferJournal journal;
    private final WorkLimits limits;

    public ScreenReceivedTransfers(TransferRepository transfers, AccountService accounts, ScreeningService screening,
            TransferJournal journal, WorkLimits limits) {
        this.transfers = transfers;
        this.accounts = accounts;
        this.screening = screening;
        this.journal = journal;
        this.limits = limits;
    }

    public long run() {
        return transfers.findOldestByStatus(TransferStatus.RECEIVED, limits.batchSize()).stream()
                .gather(Gatherers.mapConcurrent(limits.concurrency(), this::claim))
                .flatMap(Optional::stream)
                .gather(Gatherers.mapConcurrent(limits.concurrency(), this::screen))
                .count();
    }

    private Optional<Transfer> claim(Transfer received) {
        try {
            return Optional.of(transfers.save(received.startScreening()));
        } catch (ConcurrentModification _) {
            return Optional.empty();
        }
    }

    private Transfer screen(Transfer claimed) {
        Transfer screened = journal.tracing(claimed, () -> transfers.save(decideFailingClosed(claimed)));
        journal.screened(screened);
        return screened;
    }

    private Transfer decideFailingClosed(Transfer claimed) {
        try {
            ScreeningCase outcome = screening.screen(requestFor(claimed));
            return outcome.clearsTheTransfer() ? claimed.approve(outcome.reason()) : claimed.hold(outcome.reason());
        } catch (RuntimeException failure) {
            journal.screeningFailed(claimed, failure);
            return claimed.hold("screening failed: " + failure.getMessage());
        }
    }

    private ScreeningRequest requestFor(Transfer transfer) {
        TransferOrder order = transfer.order();
        String sourceHolder = accounts.find(order.sourceAccountId()).holder();
        String targetHolder = accounts.find(order.targetAccountId()).holder();
        Instant requestedAt = transfer.requestedAt();
        int earlier = transfers.countSentByBetween(order.sourceAccountId(), requestedAt.minus(RECENT), requestedAt);
        return new ScreeningRequest(transfer.id(), order.amount(), sourceHolder, targetHolder, earlier);
    }
}
