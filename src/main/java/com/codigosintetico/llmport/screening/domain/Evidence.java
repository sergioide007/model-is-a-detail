package com.codigosintetico.llmport.screening.domain;

public sealed interface Evidence {

    String answeredBy();

    record Assessed(ModelAssessment assessment, String answeredBy) implements Evidence {
    }

    record Unassessed(String why) implements Evidence {

        @Override
        public String answeredBy() {
            return "nobody";
        }
    }
}
