package com.codigosintetico.llmport.llm.infrastructure;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.shared.infrastructure.logging.PrivateData;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class ObservedProvider implements LlmProvider {

    private static final Logger LOG = LoggerFactory.getLogger("llm.provider");

    private final LlmProvider provider;

    ObservedProvider(LlmProvider provider) {
        this.provider = provider;
    }

    @Override
    public String name() {
        return provider.name();
    }

    @Override
    public Completion complete(ChatRequest request) {
        long startedAt = System.nanoTime();
        try {
            return provider.complete(request);
        } catch (LlmUnavailable failure) {
            reportFailure(request, failure, Duration.ofNanos(System.nanoTime() - startedAt));
            throw failure;
        }
    }

    private void reportFailure(ChatRequest request, LlmUnavailable failure, Duration elapsed) {
        LOG.atWarn().setMessage("llm.provider_failed").addKeyValue("provider", provider.name())
                .addKeyValue("tier", request.tier()).addKeyValue("elapsedMs", elapsed.toMillis())
                .addKeyValue("error", PrivateData.freeText(failure.getMessage())).log();
    }
}
