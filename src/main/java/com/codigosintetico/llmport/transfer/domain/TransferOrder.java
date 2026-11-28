package com.codigosintetico.llmport.transfer.domain;

import com.codigosintetico.llmport.shared.domain.Money;

public record TransferOrder(String sourceAccountId, String targetAccountId, Money amount) {

    public TransferOrder {
        if (sourceAccountId.equals(targetAccountId)) {
            throw new IllegalArgumentException("source and target accounts must differ");
        }
        if (!amount.exceedsZero()) {
            throw new IllegalArgumentException("the amount must be positive");
        }
    }
}
