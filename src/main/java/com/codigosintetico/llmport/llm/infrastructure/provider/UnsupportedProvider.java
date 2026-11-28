package com.codigosintetico.llmport.llm.infrastructure.provider;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;

public final class UnsupportedProvider implements LlmProvider {

    private final String name;
    private final String reason;

    public UnsupportedProvider(String name, String reason) {
        this.name = name;
        this.reason = reason;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public Completion complete(ChatRequest request) {
        throw new LlmUnavailable("unsupported, " + reason);
    }
}
