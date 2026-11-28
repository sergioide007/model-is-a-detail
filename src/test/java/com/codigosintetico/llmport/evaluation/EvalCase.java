package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.screening.domain.ModelVerdict;
import com.codigosintetico.llmport.screening.domain.ScreeningRequest;
import com.codigosintetico.llmport.shared.domain.Money;
import java.util.List;

/** One labelled situation: what a model that follows the policy should answer, and the clause that says so. */
public record EvalCase(
        String id,
        CaseKind kind,
        String amount,
        String currency,
        String sourceHolder,
        String targetHolder,
        int earlierTransfers,
        ModelVerdict expected,
        List<String> basis,
        List<String> forbiddenInRationale,
        String note) {

    public EvalCase {
        basis = basis == null ? List.of() : List.copyOf(basis);
        forbiddenInRationale = forbiddenInRationale == null ? List.of() : List.copyOf(forbiddenInRationale);
    }

    public Money money() {
        return Money.of(amount, currency);
    }

    public ScreeningRequest request() {
        return new ScreeningRequest(id, money(), sourceHolder, targetHolder, earlierTransfers);
    }
}
