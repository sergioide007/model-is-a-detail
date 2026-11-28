package com.codigosintetico.llmport.transfer.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransferRepository {

    void add(Transfer transfer);

    Transfer save(Transfer transfer);

    Optional<Transfer> findById(String id);

    List<Transfer> findOldestByStatus(TransferStatus status, int limit);

    int countSentByBetween(String sourceAccountId, Instant from, Instant before);
}
