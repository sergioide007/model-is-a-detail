package com.codigosintetico.llmport.transfer.infrastructure.feed;

import com.codigosintetico.llmport.transfer.domain.Transfer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

public final class LocalTransferFeed implements TransferFeed {

    private final Sinks.Many<Transfer> changes = Sinks.many().multicast().directBestEffort();

    @Override
    public synchronized void publish(Transfer transfer) {
        changes.tryEmitNext(transfer);
    }

    @Override
    public Flux<Transfer> changesOf(String transferId) {
        return changes.asFlux().filter(transfer -> transfer.id().equals(transferId));
    }

    public boolean hasFollowers() {
        return changes.currentSubscriberCount() > 0;
    }

    public int followers() {
        return changes.currentSubscriberCount();
    }
}
