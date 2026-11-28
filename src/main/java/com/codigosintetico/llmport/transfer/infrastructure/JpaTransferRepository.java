package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.shared.domain.ConcurrentModification;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferRepository;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import jakarta.persistence.OptimisticLockException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;

final class JpaTransferRepository implements TransferRepository {

    private final SpringDataTransferRepository transfers;

    JpaTransferRepository(SpringDataTransferRepository transfers) {
        this.transfers = transfers;
    }

    @Override
    public void add(Transfer transfer) {
        transfers.saveAndFlush(TransferEntity.forInsert(transfer));
    }

    @Override
    public Transfer save(Transfer transfer) {
        try {
            return transfers.saveAndFlush(TransferEntity.forUpdate(transfer)).toDomain();
        } catch (OptimisticLockingFailureException | OptimisticLockException conflict) {
            throw new ConcurrentModification("transfer " + transfer.id());
        }
    }

    @Override
    public Optional<Transfer> findById(String id) {
        return transfers.findById(id).map(TransferEntity::toDomain);
    }

    @Override
    public List<Transfer> findOldestByStatus(TransferStatus status, int limit) {
        return transfers.findByStatusOrderByRequestedAtAsc(status, PageRequest.of(0, limit)).stream()
                .map(TransferEntity::toDomain).toList();
    }

    @Override
    public int countSentByBetween(String sourceAccountId, Instant from, Instant before) {
        return transfers.countBySourceAccountIdAndRequestedAtGreaterThanEqualAndRequestedAtLessThan(
                sourceAccountId, from, before);
    }
}
