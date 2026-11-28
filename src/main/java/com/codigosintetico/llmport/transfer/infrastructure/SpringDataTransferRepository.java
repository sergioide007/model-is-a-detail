package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataTransferRepository extends JpaRepository<TransferEntity, String> {

    List<TransferEntity> findByStatusOrderByRequestedAtAsc(TransferStatus status, Pageable pageable);

    int countBySourceAccountIdAndRequestedAtGreaterThanEqualAndRequestedAtLessThan(
            String sourceAccountId, Instant from, Instant before);
}
