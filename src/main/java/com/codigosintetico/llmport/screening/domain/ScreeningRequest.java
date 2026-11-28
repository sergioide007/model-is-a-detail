package com.codigosintetico.llmport.screening.domain;

import com.codigosintetico.llmport.shared.domain.Money;

public record ScreeningRequest(
        String transferId, Money amount, String sourceHolder, String targetHolder, int earlierTransfersFromSource) {

    public String situation() {
        return "Transfer of %s %s from %s to %s. Other transfers sent by this customer in the previous 24 hours: %d."
                .formatted(amount.amount().toPlainString(), amount.currency(), sourceHolder, targetHolder,
                        earlierTransfersFromSource);
    }
}
