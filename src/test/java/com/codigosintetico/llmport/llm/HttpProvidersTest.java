package com.codigosintetico.llmport.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.infrastructure.ProviderSettings;
import com.codigosintetico.llmport.llm.infrastructure.ProviderType;
import com.codigosintetico.llmport.llm.infrastructure.provider.AnthropicProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.GeminiProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.OpenAiCompatibleProvider;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpProvidersTest {

    private static final ChatRequest QUESTION = new ChatRequest("be brief", "is it clear?", TaskTier.BALANCED);

    private final RestClient.Builder http = RestClient.builder();
    private final MockRestServiceServer vendor = MockRestServiceServer.bindTo(http).build();

    @Test
    void llm4_anOpenAiCompatibleVendorReceivesTheModelConfiguredForTheTier() {
        vendor.expect(requestTo("https://llm.test/v1/chat/completions"))
                .andExpect(header("Authorization", "Bearer secret"))
                .andExpect(jsonPath("$.model").value("mid-model"))
                .andExpect(jsonPath("$.messages[0].content").value("be brief"))
                .andRespond(withSuccess("""
                        {"choices":[{"message":{"content":"yes"}}],
                         "usage":{"prompt_tokens":12,"completion_tokens":3}}""", MediaType.APPLICATION_JSON));

        Completion answer = new OpenAiCompatibleProvider("nvidia", settings(), http).complete(QUESTION);

        assertThat(answer.text()).isEqualTo("yes");
        assertThat(answer.model()).isEqualTo("mid-model");
        assertThat(answer.tokens()).isEqualTo(new TokenUsage(12, 3));
    }

    @Test
    void llm4_geminiReceivesItsOwnWireFormatBehindTheSameTemplate() {
        vendor.expect(requestTo("https://llm.test/v1/models/mid-model:generateContent"))
                .andExpect(header("x-goog-api-key", "secret"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("is it clear?"))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"yes"}]}}],
                         "usageMetadata":{"promptTokenCount":12,"candidatesTokenCount":3}}""",
                        MediaType.APPLICATION_JSON));

        Completion answer = new GeminiProvider("gemini", settings(), http).complete(QUESTION);

        assertThat(answer.text()).isEqualTo("yes");
        assertThat(answer.tokens()).isEqualTo(new TokenUsage(12, 3));
    }

    @Test
    void llm4_anthropicReceivesItsOwnWireFormatBehindTheSameTemplate() {
        vendor.expect(requestTo("https://llm.test/v1/messages"))
                .andExpect(header("x-api-key", "secret"))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andExpect(jsonPath("$.system").value("be brief"))
                .andRespond(withSuccess("""
                        {"content":[{"type":"text","text":"yes"}],
                         "usage":{"input_tokens":12,"output_tokens":3}}""", MediaType.APPLICATION_JSON));

        Completion answer = new AnthropicProvider("anthropic", settings(), http).complete(QUESTION);

        assertThat(answer.text()).isEqualTo("yes");
        assertThat(answer.tokens()).isEqualTo(new TokenUsage(12, 3));
    }

    @Test
    void llm3_aVendorErrorBecomesLlmUnavailable() {
        vendor.expect(requestTo("https://llm.test/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> new OpenAiCompatibleProvider("nvidia", settings(), http).complete(QUESTION))
                .isInstanceOf(LlmUnavailable.class);
    }

    @Test
    void llm3_anAnswerWithoutTextBecomesLlmUnavailable() {
        vendor.expect(requestTo("https://llm.test/v1/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> new OpenAiCompatibleProvider("nvidia", settings(), http).complete(QUESTION))
                .isInstanceOf(LlmUnavailable.class).hasMessageContaining("no text");
    }

    private static ProviderSettings settings() {
        return new ProviderSettings(ProviderType.OPENAI_COMPATIBLE, true, "https://llm.test/v1", "secret",
                Map.of(TaskTier.BALANCED, "mid-model"), FakeScenario.CLEAR);
    }
}
