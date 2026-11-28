package com.codigosintetico.llmport.transfer.application;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.shared.domain.NotFound;
import com.codigosintetico.llmport.transfer.domain.IdempotencyStore;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.domain.TransferRepository;
import java.time.Clock;
import java.util.UUID;

public final class RequestTransfer {

    private final TransferRepository transfers;
    private final IdempotencyStore idempotency;
    private final AccountService accounts;
    private final TransferJournal journal;
    private final Clock clock;

    public RequestTransfer(TransferRepository transfers, IdempotencyStore idempotency, AccountService accounts,
            TransferJournal journal, Clock clock) {
        this.transfers = transfers;
        this.idempotency = idempotency;
        this.accounts = accounts;
        this.journal = journal;
        this.clock = clock;
    }

    public Transfer handle(Caller customer, String idempotencyKey, TransferOrder order) {
        accounts.requireOwnedBy(customer, order.sourceAccountId());
        accounts.find(order.targetAccountId());
        String candidateId = UUID.randomUUID().toString();
        String ownerId = idempotency.transferIdOwning(customer.id() + "/" + idempotencyKey, candidateId);
        return ownerId.equals(candidateId) ? receive(candidateId, order) : alreadyReceived(ownerId);
    }

    private Transfer receive(String id, TransferOrder order) {
        Transfer received = Transfer.receive(id, order, clock.instant());
        transfers.add(received);
        journal.received(received);
        return received;
    }

    private Transfer alreadyReceived(String id) {
        Transfer original = transfers.findById(id).orElseThrow(() -> new NotFound("transfer", id));
        journal.receivedAgain(original);
        return original;
    }
}
