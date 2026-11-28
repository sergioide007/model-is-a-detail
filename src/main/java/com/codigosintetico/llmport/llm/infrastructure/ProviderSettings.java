package com.codigosintetico.llmport.llm.infrastructure;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.context.properties.bind.DefaultValue;

public record ProviderSettings(
        ProviderType type,
        @DefaultValue("true") boolean enabled,
        String baseUrl,
        String apiKey,
        @DefaultValue Map<TaskTier, String> models,
        @DefaultValue("CLEAR") FakeScenario scenario) {

    public Optional<String> reasonItCannotBeUsed() {
        if (!enabled) {
            return Optional.of("disabled by configuration");
        }
        if (type != ProviderType.FAKE && isBlank(apiKey)) {
            return Optional.of("no API key configured");
        }
        return Optional.empty();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
