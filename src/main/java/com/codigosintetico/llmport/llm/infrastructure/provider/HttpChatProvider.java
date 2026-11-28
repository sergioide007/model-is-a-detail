package com.codigosintetico.llmport.llm.infrastructure.provider;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.infrastructure.ProviderSettings;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

public abstract class HttpChatProvider implements LlmProvider {

    protected static final int MAX_ANSWER_TOKENS = 300;

    private final String name;
    private final Map<TaskTier, String> models;
    private final RestClient http;

    protected HttpChatProvider(String name, ProviderSettings settings, RestClient.Builder http) {
        this.name = name;
        this.models = Map.copyOf(settings.models());
        this.http = http.baseUrl(settings.baseUrl())
                .defaultHeaders(headers -> authenticate(headers, settings.apiKey()))
                .build();
    }

    protected abstract void authenticate(HttpHeaders headers, String apiKey);

    protected abstract String pathTemplate();

    protected abstract Map<String, Object> payloadFor(String model, ChatRequest request);

    protected abstract String textOf(JsonNode answer);

    protected abstract TokenUsage tokensOf(JsonNode answer);

    @Override
    public final String name() {
        return name;
    }

    @Override
    public final Completion complete(ChatRequest request) {
        String model = modelFor(request.tier());
        long startedAt = System.nanoTime();
        JsonNode answer = exchange(model, request);
        Duration latency = Duration.ofNanos(System.nanoTime() - startedAt);
        return new Completion(nonBlank(textOf(answer)), name, model, tokensOf(answer), latency);
    }

    private String modelFor(TaskTier tier) {
        String model = models.get(tier);
        if (model == null) {
            throw new LlmUnavailable("no model configured for tier " + tier);
        }
        return model;
    }

    private JsonNode exchange(String model, ChatRequest request) {
        try {
            return http.post().uri(pathTemplate(), model).body(payloadFor(model, request))
                    .retrieve().body(JsonNode.class);
        } catch (RestClientException failure) {
            throw new LlmUnavailable(failure.getMessage());
        }
    }

    private static String nonBlank(String text) {
        if (text.isBlank()) {
            throw new LlmUnavailable("the provider returned no text");
        }
        return text;
    }
}
