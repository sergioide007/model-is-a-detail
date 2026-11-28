package com.codigosintetico.llmport.llm.domain.model;

import com.codigosintetico.llmport.llm.domain.exception.AgentDomainException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public record CaseFacts(String caseId, Map<String, String> facts) {

    public CaseFacts {
        if (caseId == null || caseId.isBlank()) {
            throw new AgentDomainException("CaseFacts caseId must not be blank");
        }
        facts = facts == null ? Map.of() : Map.copyOf(facts);
    }

    public CaseFacts withFact(String key, String value) {
        if (key == null || key.isBlank()) {
            throw new AgentDomainException("Fact key must not be blank");
        }
        Map<String, String> updated = new LinkedHashMap<>(facts);
        updated.put(key, value == null ? "" : value);
        return new CaseFacts(caseId, updated);
    }

    public String asContextBlock() {
        String entries = facts.entrySet().stream()
                .map(entry -> "- " + entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining("\n"));
        return "[CASE_FACTS id=" + caseId + "]\n" + entries;
    }
}
