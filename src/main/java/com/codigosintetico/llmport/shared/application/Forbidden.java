package com.codigosintetico.llmport.shared.application;

public class Forbidden extends RuntimeException {

    public Forbidden(String why) {
        super(why);
    }
}
