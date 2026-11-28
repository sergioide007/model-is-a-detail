package com.codigosintetico.llmport.policy.infrastructure.embedding;

import com.codigosintetico.llmport.policy.domain.Embedder;
import com.codigosintetico.llmport.policy.domain.Embedding;
import com.codigosintetico.llmport.policy.infrastructure.PolicyProperties.EmbedderSettings;
import java.util.Map;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public final class OpenAiCompatibleEmbedder implements Embedder {

    private final RestClient http;
    private final String model;

    public OpenAiCompatibleEmbedder(EmbedderSettings settings, RestClient.Builder http) {
        this.model = settings.model();
        this.http = http.baseUrl(settings.baseUrl())
                .defaultHeaders(headers -> headers.setBearerAuth(settings.apiKey()))
                .build();
    }

    @Override
    public Embedding embed(String text) {
        JsonNode answer = http.post().uri("/embeddings").body(Map.of("model", model, "input", text))
                .retrieve().body(JsonNode.class);
        return new Embedding(valuesOf(answer.path("data").path(0).path("embedding")));
    }

    private static float[] valuesOf(JsonNode vector) {
        float[] values = new float[vector.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = vector.path(i).floatValue();
        }
        return values;
    }
}
