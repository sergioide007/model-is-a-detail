package com.codigosintetico.llmport.llm.domain;

public record ChatRequest(String system, String user, TaskTier tier) {
}
