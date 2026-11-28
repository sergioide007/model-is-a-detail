package com.codigosintetico.llmport.llm.application;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ProviderChain implements LlmGateway {

    private final List<LlmProvider> providers;

    public ProviderChain(List<LlmProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    @Override
    public Completion complete(ChatRequest request) {
        List<String> failures = new ArrayList<>();
        return providers.stream()
                .flatMap(provider -> answerOrFailure(provider, request, failures).stream())
                .findFirst()
                .orElseThrow(() -> new LlmUnavailable("no provider answered [" + String.join("; ", failures) + "]"));
    }

    private static Optional<Completion> answerOrFailure(
            LlmProvider provider, ChatRequest request, List<String> failures) {
        try {
            return Optional.of(provider.complete(request));
        } catch (LlmUnavailable failure) {
            failures.add(provider.name() + ": " + failure.getMessage());
            return Optional.empty();
        }
    }
}
