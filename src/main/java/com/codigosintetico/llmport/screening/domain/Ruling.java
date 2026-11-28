package com.codigosintetico.llmport.screening.domain;

public record Ruling(ScreeningDecision decision, ScreeningGround ground, String reason) {

    static Ruling cleared(String reason) {
        return new Ruling(ScreeningDecision.CLEARED, ScreeningGround.CLEAR_ASSESSMENT, reason);
    }

    static Ruling held(ScreeningGround ground, String reason) {
        return new Ruling(ScreeningDecision.HELD, ground, reason);
    }
}
