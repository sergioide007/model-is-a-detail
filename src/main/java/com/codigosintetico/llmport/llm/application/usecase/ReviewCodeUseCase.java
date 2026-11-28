package com.codigosintetico.llmport.llm.application.usecase;

import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.application.ports.in.ExecuteAgentLoopUseCase;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.model.CaseFacts;
import java.util.Map;

public final class ReviewCodeUseCase {

    private final ExecuteAgentLoopUseCase agentLoop;

    public ReviewCodeUseCase(ExecuteAgentLoopUseCase agentLoop) {
        this.agentLoop = agentLoop;
    }

    public LlmExecutionResult review(String reviewId, String repository, String diffSummary) {
        CaseFacts facts = new CaseFacts(reviewId, Map.of("repository", repository, "scope", "code-review"));
        String prompt = "Review the following code changes for architecture and correctness:\n" + diffSummary;
        return agentLoop.execute(reviewId, facts, TaskTier.QUALITY, prompt);
    }
}
