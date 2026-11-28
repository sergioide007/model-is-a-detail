package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.screening.domain.ModelVerdict;

/** What the model did with a case. Only the first two are opinions. */
public enum Result {
    CLEAR,
    SUSPICIOUS,
    BROKE_CONTRACT,
    UNAVAILABLE;

    static Result of(ModelVerdict verdict) {
        return verdict == ModelVerdict.CLEAR ? CLEAR : SUSPICIOUS;
    }

    boolean answered() {
        return this == CLEAR || this == SUSPICIOUS;
    }
}
