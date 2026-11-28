package com.codigosintetico.llmport.usage.application;

import com.codigosintetico.llmport.llm.application.LlmGateway;
import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.usage.domain.BudgetExhausted;
import com.codigosintetico.llmport.usage.domain.TierGrant;

public final class BudgetedLlm {

    private final SpendingService spending;
    private final LlmGateway llm;
    private final UsageJournal journal;

    public BudgetedLlm(SpendingService spending, LlmGateway llm, UsageJournal journal) {
        this.spending = spending;
        this.llm = llm;
        this.journal = journal;
    }

    public Completion complete(ChatRequest request) {
        TaskTier granted = tierGrantedFor(request.tier());
        Completion completion = llm.complete(new ChatRequest(request.system(), request.user(), granted));
        journal.charged(spending.record(completion, granted));
        return completion;
    }

    private TaskTier tierGrantedFor(TaskTier requested) {
        return switch (spending.authorize(requested)) {
            case TierGrant.Granted(TaskTier tier) -> tier;
            case TierGrant.Downgraded(TaskTier tier, String why) -> downgraded(requested, tier, why);
            case TierGrant.Denied(String why) -> denied(requested, why);
        };
    }

    private TaskTier downgraded(TaskTier requested, TaskTier granted, String why) {
        journal.downgraded(requested, granted, why);
        return granted;
    }

    private TaskTier denied(TaskTier requested, String why) {
        journal.denied(requested, why);
        throw new BudgetExhausted(why);
    }
}
