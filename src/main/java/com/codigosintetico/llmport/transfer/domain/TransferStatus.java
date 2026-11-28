package com.codigosintetico.llmport.transfer.domain;

import java.util.Map;
import java.util.Set;

public enum TransferStatus {
    RECEIVED,
    SCREENING,
    APPROVED,
    HELD,
    REJECTED,
    SETTLED;

    private static final Map<TransferStatus, Set<TransferStatus>> ALLOWED_NEXT = Map.of(
            RECEIVED, Set.of(SCREENING),
            SCREENING, Set.of(APPROVED, HELD),
            HELD, Set.of(APPROVED, REJECTED),
            APPROVED, Set.of(SETTLED, REJECTED),
            REJECTED, Set.of(),
            SETTLED, Set.of());

    public boolean canBecome(TransferStatus next) {
        return ALLOWED_NEXT.get(this).contains(next);
    }
}
