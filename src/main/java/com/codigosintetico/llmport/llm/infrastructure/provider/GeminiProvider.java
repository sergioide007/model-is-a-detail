package com.codigosintetico.llmport.llm.infrastructure.provider;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.infrastructure.ProviderSettings;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public final class GeminiProvider extends HttpChatProvider {

    public GeminiProvider(String name, ProviderSettings settings, RestClient.Builder http) {
        super(name, settings, http);
    }

    @Override
    protected void authenticate(HttpHeaders headers, String apiKey) {
        headers.set("x-goog-api-key", apiKey);
    }

    @Override
    protected String pathTemplate() {
        return "/models/{model}:generateContent";
    }

    @Override
    protected Map<String, Object> payloadFor(String model, ChatRequest request) {
        return Map.of(
                "systemInstruction", Map.of("parts", partsOf(request.system())),
                "contents", List.of(Map.of("role", "user", "parts", partsOf(request.user()))),
                "generationConfig", Map.of("temperature", 0, "maxOutputTokens", MAX_ANSWER_TOKENS));
    }

    @Override
    protected String textOf(JsonNode answer) {
        return answer.path("candidates").path(0).path("content").path("parts").path(0).path("text").asString("");
    }

    @Override
    protected TokenUsage tokensOf(JsonNode answer) {
        JsonNode usage = answer.path("usageMetadata");
        return new TokenUsage(usage.path("promptTokenCount").asInt(0), usage.path("candidatesTokenCount").asInt(0));
    }

    private static List<Map<String, String>> partsOf(String text) {
        return List.of(Map.of("text", text));
    }
}
