package com.codigosintetico.llmport.shared.domain;

public class Conflict extends RuntimeException {

    public Conflict(String message) {
        super(message);
    }
}
