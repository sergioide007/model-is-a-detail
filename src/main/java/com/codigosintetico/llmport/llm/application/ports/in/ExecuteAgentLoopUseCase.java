package com.codigosintetico.llmport.llm.application.ports.in;

import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.model.CaseFacts;

public interface ExecuteAgentLoopUseCase {

    LlmExecutionResult execute(String sessionId, CaseFacts caseFacts, TaskTier tier, String userPrompt);
}
