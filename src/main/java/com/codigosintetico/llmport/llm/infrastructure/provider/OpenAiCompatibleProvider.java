package com.codigosintetico.llmport.llm.infrastructure.provider;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.infrastructure.ProviderSettings;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public final class OpenAiCompatibleProvider extends HttpChatProvider {

    public OpenAiCompatibleProvider(String name, ProviderSettings settings, RestClient.Builder http) {
        super(name, settings, http);
    }

    @Override
    protected void authenticate(HttpHeaders headers, String apiKey) {
        headers.setBearerAuth(apiKey);
    }

    @Override
    protected String pathTemplate() {
        return "/chat/completions";
    }

    @Override
    protected Map<String, Object> payloadFor(String model, ChatRequest request) {
        List<Map<String, String>> messages = List.of(
                Map.of("role", "system", "content", request.system()),
                Map.of("role", "user", "content", request.user()));
        return Map.of("model", model, "messages", messages, "temperature", 0, "max_tokens", MAX_ANSWER_TOKENS);
    }

    @Override
    protected String textOf(JsonNode answer) {
        return answer.path("choices").path(0).path("message").path("content").asString("");
    }

    @Override
    protected TokenUsage tokensOf(JsonNode answer) {
        JsonNode usage = answer.path("usage");
        return new TokenUsage(usage.path("prompt_tokens").asInt(0), usage.path("completion_tokens").asInt(0));
    }
}
