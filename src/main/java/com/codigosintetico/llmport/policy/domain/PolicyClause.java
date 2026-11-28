package com.codigosintetico.llmport.policy.domain;

public record PolicyClause(String id, String title, String text) {

    public String searchableText() {
        return title + ". " + text;
    }
}
