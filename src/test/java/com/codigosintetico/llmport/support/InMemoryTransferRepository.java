package com.codigosintetico.llmport.support;

import com.codigosintetico.llmport.shared.domain.ConcurrentModification;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferRepository;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryTransferRepository implements TransferRepository {

    private final Map<String, Transfer> transfersById = new ConcurrentHashMap<>();

    @Override
    public void add(Transfer transfer) {
        transfersById.put(transfer.id(), transfer);
    }

    @Override
    public synchronized Transfer save(Transfer transfer) {
        if (transfersById.get(transfer.id()).version() != transfer.version()) {
            throw new ConcurrentModification("transfer " + transfer.id());
        }
        Transfer stored = transfer.storedAsVersion(transfer.version() + 1);
        transfersById.put(stored.id(), stored);
        return stored;
    }

    @Override
    public Optional<Transfer> findById(String id) {
        return Optional.ofNullable(transfersById.get(id));
    }

    @Override
    public List<Transfer> findOldestByStatus(TransferStatus status, int limit) {
        return transfersById.values().stream().filter(transfer -> transfer.status() == status)
                .sorted(Comparator.comparing(Transfer::requestedAt)).limit(limit).toList();
    }

    @Override
    public int countSentByBetween(String sourceAccountId, Instant from, Instant before) {
        return (int) transfersById.values().stream()
                .filter(transfer -> transfer.order().sourceAccountId().equals(sourceAccountId))
                .filter(transfer -> !transfer.requestedAt().isBefore(from))
                .filter(transfer -> transfer.requestedAt().isBefore(before)).count();
    }
}
