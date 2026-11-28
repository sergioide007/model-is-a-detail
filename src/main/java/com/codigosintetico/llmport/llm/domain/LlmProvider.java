package com.codigosintetico.llmport.llm.domain;

public interface LlmProvider {

    String name();

    Completion complete(ChatRequest request);
}
