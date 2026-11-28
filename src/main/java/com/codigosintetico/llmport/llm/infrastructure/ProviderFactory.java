package com.codigosintetico.llmport.llm.infrastructure;

import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.AnthropicProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.GeminiProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.OpenAiCompatibleProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.UnsupportedProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.ScriptedFakeProvider;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

public final class ProviderFactory {

    private static final Logger LOG = LoggerFactory.getLogger("llm.provider");

    private final Map<String, ProviderSettings> declared;
    private final Supplier<RestClient.Builder> http;

    public ProviderFactory(Map<String, ProviderSettings> declared, Supplier<RestClient.Builder> http) {
        this.declared = Map.copyOf(declared);
        this.http = http;
    }

    public LlmProvider providerNamed(String name) {
        ProviderSettings settings = declared.get(name);
        if (settings == null) {
            return unsupported(name, "not declared under llm.providers");
        }
        return settings.reasonItCannotBeUsed()
                .map(reason -> unsupported(name, reason))
                .orElseGet(() -> create(name, settings));
    }

    private static LlmProvider unsupported(String name, String reason) {
        LOG.atWarn().setMessage("llm.provider_unsupported").addKeyValue("provider", name)
                .addKeyValue("reason", reason).log();
        return new UnsupportedProvider(name, reason);
    }

    private LlmProvider create(String name, ProviderSettings settings) {
        return switch (settings.type()) {
            case OPENAI_COMPATIBLE -> new OpenAiCompatibleProvider(name, settings, http.get());
            case GEMINI -> new GeminiProvider(name, settings, http.get());
            case ANTHROPIC -> new AnthropicProvider(name, settings, http.get());
            case FAKE -> new ScriptedFakeProvider(name, settings.scenario());
        };
    }
}
