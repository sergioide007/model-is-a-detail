package com.codigosintetico.llmport.llm.domain.model;

import com.codigosintetico.llmport.llm.domain.exception.AgentDomainException;
import java.util.Map;

public record ToolCall(String id, String name, Map<String, Object> arguments) {

    public ToolCall {
        requireNonBlank(id, "ToolCall id must not be blank");
        requireNonBlank(name, "ToolCall name must not be blank");
        arguments = arguments == null ? Map.of() : Map.copyOf(arguments);
    }

    private static void requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new AgentDomainException(message);
        }
    }
}
