package com.codigosintetico.llmport.llm.infrastructure;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("llm")
public record LlmProperties(List<String> chain, Duration timeout, Map<String, ProviderSettings> providers) {
}
