package com.codigosintetico.llmport.transfer.infrastructure.idempotency;

import com.codigosintetico.llmport.transfer.domain.IdempotencyStore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryIdempotencyStore implements IdempotencyStore {

    private final Map<String, String> transferIdsByKey = new ConcurrentHashMap<>();

    @Override
    public String transferIdOwning(String idempotencyKey, String candidateTransferId) {
        String owner = transferIdsByKey.putIfAbsent(idempotencyKey, candidateTransferId);
        return owner == null ? candidateTransferId : owner;
    }
}
