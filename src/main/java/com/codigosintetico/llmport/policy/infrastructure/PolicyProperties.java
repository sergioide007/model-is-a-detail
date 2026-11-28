package com.codigosintetico.llmport.policy.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("policy")
public record PolicyProperties(int clausesPerQuestion, int embeddingDimensions, EmbedderSettings embedder) {

    public record EmbedderSettings(String baseUrl, String apiKey, String model) {
    }
}
