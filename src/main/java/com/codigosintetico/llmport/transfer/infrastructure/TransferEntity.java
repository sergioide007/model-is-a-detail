package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transfers")
class TransferEntity {

    @Id
    @Column(length = 64, nullable = false)
    private String id;

    @Column(name = "source_account_id", length = 64, nullable = false)
    private String sourceAccountId;

    @Column(name = "target_account_id", length = 64, nullable = false)
    private String targetAccountId;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(length = 3, nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(length = 16, nullable = false)
    private TransferStatus status;

    @Column(length = 2000, nullable = false)
    private String reason;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected TransferEntity() {
    }

    static TransferEntity forInsert(Transfer transfer) {
        return from(transfer, null);
    }

    static TransferEntity forUpdate(Transfer transfer) {
        return from(transfer, transfer.version());
    }

    private static TransferEntity from(Transfer transfer, Long version) {
        TransferEntity entity = new TransferEntity();
        entity.id = transfer.id();
        entity.status = transfer.status();
        entity.reason = transfer.reason();
        entity.requestedAt = transfer.requestedAt();
        entity.version = version;
        entity.assignOrder(transfer.order());
        return entity;
    }

    private void assignOrder(TransferOrder order) {
        this.sourceAccountId = order.sourceAccountId();
        this.targetAccountId = order.targetAccountId();
        this.amount = order.amount().amount();
        this.currency = order.amount().currency();
    }

    Transfer toDomain() {
        TransferOrder order = new TransferOrder(sourceAccountId, targetAccountId, new Money(amount, currency));
        return new Transfer(id, order, status, reason, requestedAt, version);
    }
}
