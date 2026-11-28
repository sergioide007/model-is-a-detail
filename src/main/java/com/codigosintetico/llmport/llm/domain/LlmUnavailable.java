package com.codigosintetico.llmport.llm.domain;

public class LlmUnavailable extends RuntimeException {

    public LlmUnavailable(String reason) {
        super(reason);
    }
}
