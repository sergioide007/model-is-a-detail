package com.codigosintetico.llmport.shared.domain;

public class NotFound extends RuntimeException {

    public NotFound(String what, String id) {
        super(what + " " + id + " not found");
    }
}
