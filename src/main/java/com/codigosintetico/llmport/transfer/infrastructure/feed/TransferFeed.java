package com.codigosintetico.llmport.transfer.infrastructure.feed;

import com.codigosintetico.llmport.transfer.domain.Transfer;
import reactor.core.publisher.Flux;

public interface TransferFeed {

    void publish(Transfer transfer);

    Flux<Transfer> changesOf(String transferId);
}
