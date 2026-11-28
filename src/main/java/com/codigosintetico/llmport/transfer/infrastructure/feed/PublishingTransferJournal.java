package com.codigosintetico.llmport.transfer.infrastructure.feed;

import com.codigosintetico.llmport.transfer.application.TransferJournal;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import java.util.function.Supplier;

public final class PublishingTransferJournal implements TransferJournal {

    private final TransferJournal journal;
    private final TransferFeed feed;

    public PublishingTransferJournal(TransferJournal journal, TransferFeed feed) {
        this.journal = journal;
        this.feed = feed;
    }

    @Override
    public void received(Transfer transfer) {
        journal.received(transfer);
        feed.publish(transfer);
    }

    @Override
    public void receivedAgain(Transfer transfer) {
        journal.receivedAgain(transfer);
    }

    @Override
    public <T> T tracing(Transfer transfer, Supplier<T> work) {
        return journal.tracing(transfer, work);
    }

    @Override
    public void screened(Transfer transfer) {
        journal.screened(transfer);
        feed.publish(transfer);
    }

    @Override
    public void screeningFailed(Transfer transfer, RuntimeException failure) {
        journal.screeningFailed(transfer, failure);
    }

    @Override
    public void settlementOutcome(Transfer transfer) {
        journal.settlementOutcome(transfer);
        feed.publish(transfer);
    }

    @Override
    public void settlementRolledBack(int transfers) {
        journal.settlementRolledBack(transfers);
    }

    @Override
    public void reviewedBy(String reviewer, Transfer transfer) {
        journal.reviewedBy(reviewer, transfer);
        feed.publish(transfer);
    }
}
