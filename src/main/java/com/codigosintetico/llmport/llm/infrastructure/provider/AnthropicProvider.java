package com.codigosintetico.llmport.llm.infrastructure.provider;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.infrastructure.ProviderSettings;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public final class AnthropicProvider extends HttpChatProvider {

    private static final String API_VERSION = "2023-06-01";

    public AnthropicProvider(String name, ProviderSettings settings, RestClient.Builder http) {
        super(name, settings, http);
    }

    @Override
    protected void authenticate(HttpHeaders headers, String apiKey) {
        headers.set("x-api-key", apiKey);
        headers.set("anthropic-version", API_VERSION);
    }

    @Override
    protected String pathTemplate() {
        return "/messages";
    }

    @Override
    protected Map<String, Object> payloadFor(String model, ChatRequest request) {
        List<Map<String, String>> messages = List.of(Map.of("role", "user", "content", request.user()));
        return Map.of("model", model, "max_tokens", MAX_ANSWER_TOKENS,
                "system", request.system(), "messages", messages);
    }

    @Override
    protected String textOf(JsonNode answer) {
        return answer.path("content").path(0).path("text").asString("");
    }

    @Override
    protected TokenUsage tokensOf(JsonNode answer) {
        JsonNode usage = answer.path("usage");
        return new TokenUsage(usage.path("input_tokens").asInt(0), usage.path("output_tokens").asInt(0));
    }
}
