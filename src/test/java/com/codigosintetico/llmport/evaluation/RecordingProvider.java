package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import java.util.Optional;

/** Decorates a provider to remember what it answered, so tokens and model survive the agent. One call at a time. */
public final class RecordingProvider implements LlmProvider {

    private final LlmProvider inner;
    private Completion last;

    public RecordingProvider(LlmProvider inner) {
        this.inner = inner;
    }

    @Override
    public String name() {
        return inner.name();
    }

    @Override
    public Completion complete(ChatRequest request) {
        last = null;
        Completion completion = inner.complete(request);
        last = completion;
        return completion;
    }

    /** The completion of the last call, or empty when the provider failed. Reading it clears it. */
    public Optional<Completion> take() {
        Optional<Completion> seen = Optional.ofNullable(last);
        last = null;
        return seen;
    }
}
