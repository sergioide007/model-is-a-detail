package com.codigosintetico.llmport.llm.application;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;

public interface LlmGateway {

    Completion complete(ChatRequest request);
}
