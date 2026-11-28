package com.codigosintetico.llmport.prompt.domain;

public class UnresolvedPlaceholder extends RuntimeException {

    public UnresolvedPlaceholder(String promptId, String placeholder) {
        super("prompt " + promptId + " has no value for " + placeholder);
    }
}
