package com.codigosintetico.llmport.screening.domain;

public class MalformedAssessment extends RuntimeException {

    public MalformedAssessment(String why) {
        super(why);
    }
}
