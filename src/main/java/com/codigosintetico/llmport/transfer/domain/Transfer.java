package com.codigosintetico.llmport.transfer.domain;

import java.time.Instant;

public record Transfer(
        String id, TransferOrder order, TransferStatus status, String reason, Instant requestedAt, long version) {

    public static Transfer receive(String id, TransferOrder order, Instant now) {
        return new Transfer(id, order, TransferStatus.RECEIVED, "received", now, 0);
    }

    public Transfer startScreening() {
        return become(TransferStatus.SCREENING, "being screened");
    }

    public Transfer approve(String why) {
        return become(TransferStatus.APPROVED, why);
    }

    public Transfer hold(String why) {
        return become(TransferStatus.HELD, why);
    }

    public Transfer reject(String why) {
        return become(TransferStatus.REJECTED, why);
    }

    public Transfer settle() {
        return become(TransferStatus.SETTLED, "settled");
    }

    public Transfer releaseBy(String reviewer) {
        return afterHumanReview(TransferStatus.APPROVED, "released by " + reviewer);
    }

    public Transfer rejectBy(String reviewer) {
        return afterHumanReview(TransferStatus.REJECTED, "rejected by " + reviewer);
    }

    public Transfer storedAsVersion(long storedVersion) {
        return new Transfer(id, order, status, reason, requestedAt, storedVersion);
    }

    private Transfer afterHumanReview(TransferStatus next, String why) {
        if (status != TransferStatus.HELD) {
            throw new IllegalTransition(this, next);
        }
        return become(next, why);
    }

    private Transfer become(TransferStatus next, String why) {
        if (!status.canBecome(next)) {
            throw new IllegalTransition(this, next);
        }
        return new Transfer(id, order, next, why, requestedAt, version);
    }
}
