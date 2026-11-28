package com.codigosintetico.llmport.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.infrastructure.ProviderFactory;
import com.codigosintetico.llmport.llm.infrastructure.ProviderSettings;
import com.codigosintetico.llmport.llm.infrastructure.ProviderType;
import com.codigosintetico.llmport.llm.infrastructure.provider.AnthropicProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.UnsupportedProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.ScriptedFakeProvider;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class ProviderSelectionTest {

    private static final ChatRequest QUESTION = new ChatRequest("system", "user", TaskTier.FAST);
    private static final Map<TaskTier, String> MODELS = Map.of(TaskTier.FAST, "small");

    private final ProviderFactory factory = new ProviderFactory(Map.of(
            "anthropic", settings(ProviderType.ANTHROPIC, true, "secret"),
            "gemini", settings(ProviderType.GEMINI, true, ""),
            "nvidia", settings(ProviderType.OPENAI_COMPATIBLE, false, "secret"),
            "fake", settings(ProviderType.FAKE, true, null)), RestClient::builder);

    @Test
    void llm1_theConfiguredTypeSelectsTheStrategy() {
        assertThat(factory.providerNamed("anthropic")).isInstanceOf(AnthropicProvider.class);
        assertThat(factory.providerNamed("fake")).isInstanceOf(ScriptedFakeProvider.class);
    }

    @Test
    void llm2_aProviderWithoutCredentialsIsUnsupportedAndSaysWhy() {
        assertUnsupported(factory.providerNamed("gemini"), "no API key configured");
    }

    @Test
    void llm2_aDisabledProviderIsUnsupportedAndSaysWhy() {
        assertUnsupported(factory.providerNamed("nvidia"), "disabled by configuration");
    }

    @Test
    void llm2_aProviderThatWasNeverDeclaredIsUnsupportedAndSaysWhy() {
        assertUnsupported(factory.providerNamed("typo"), "not declared");
    }

    private static void assertUnsupported(LlmProvider provider, String reason) {
        assertThat(provider).isInstanceOf(UnsupportedProvider.class);
        assertThatThrownBy(() -> provider.complete(QUESTION))
                .isInstanceOf(LlmUnavailable.class).hasMessageContaining(reason);
    }

    private static ProviderSettings settings(ProviderType type, boolean enabled, String apiKey) {
        return new ProviderSettings(type, enabled, "https://llm.test/v1", apiKey, MODELS, FakeScenario.CLEAR);
    }
}
