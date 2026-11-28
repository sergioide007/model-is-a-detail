package com.codigosintetico.llmport.support;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.application.ScreeningJournal;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.transfer.application.TransferJournal;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.usage.application.UsageJournal;
import com.codigosintetico.llmport.usage.domain.LlmCall;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

public final class RecordingJournal implements TransferJournal, ScreeningJournal, UsageJournal {

    private final List<String> events = new CopyOnWriteArrayList<>();

    public List<String> events() {
        return List.copyOf(events);
    }

    @Override
    public void received(Transfer transfer) {
        events.add("transfer.received " + transfer.status());
    }

    @Override
    public void receivedAgain(Transfer transfer) {
        events.add("transfer.received_again " + transfer.status());
    }

    @Override
    public <T> T tracing(Transfer transfer, Supplier<T> work) {
        return work.get();
    }

    @Override
    public void screened(Transfer transfer) {
        events.add("transfer.screened " + transfer.status());
    }

    @Override
    public void screeningFailed(Transfer transfer, RuntimeException failure) {
        events.add("transfer.screening_failed " + transfer.status());
    }

    @Override
    public void settlementOutcome(Transfer transfer) {
        events.add("transfer.settlement " + transfer.status());
    }

    @Override
    public void settlementRolledBack(int transfers) {
        events.add("settlement.rolled_back " + transfers);
    }

    @Override
    public void reviewedBy(String reviewer, Transfer transfer) {
        events.add("transfer.reviewed " + transfer.status() + " by " + reviewer);
    }

    @Override
    public void decided(ScreeningCase decided, TaskTier requestedTier) {
        events.add("screening.decided " + decided.ground());
    }

    @Override
    public void charged(LlmCall call) {
        events.add("llm.charged " + call.tier());
    }

    @Override
    public void downgraded(TaskTier requested, TaskTier granted, String why) {
        events.add("budget.downgraded " + requested + "->" + granted);
    }

    @Override
    public void denied(TaskTier requested, String why) {
        events.add("budget.denied " + requested);
    }
}
