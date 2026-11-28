package com.codigosintetico.llmport.llm.domain;

import java.time.Duration;

public record Completion(String text, String provider, String model, TokenUsage tokens, Duration latency) {
}
