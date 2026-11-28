package com.codigosintetico.llmport.llm.application.ports.out;

import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.application.dto.LlmRequest;

public interface LlmPort {

    LlmExecutionResult execute(LlmRequest request);
}
