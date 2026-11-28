package com.codigosintetico.llmport.transfer.application;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.account.domain.InsufficientFunds;
import com.codigosintetico.llmport.shared.application.UnitOfWork;
import com.codigosintetico.llmport.shared.domain.ConcurrentModification;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.domain.TransferRepository;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Gatherers;

public final class SettleApprovedTransfers {

    private final TransferRepository transfers;
    private final AccountService accounts;
    private final UnitOfWork unitOfWork;
    private final TransferJournal journal;
    private final BatchLimits limits;

    public SettleApprovedTransfers(TransferRepository transfers, AccountService accounts, UnitOfWork unitOfWork,
            TransferJournal journal, BatchLimits limits) {
        this.transfers = transfers;
        this.accounts = accounts;
        this.unitOfWork = unitOfWork;
        this.journal = journal;
        this.limits = limits;
    }

    public int run() {
        return transfers.findOldestByStatus(TransferStatus.APPROVED, limits.batchSize()).stream()
                .gather(Gatherers.windowFixed(limits.chunkSize()))
                .mapToInt(this::settleChunkAtomically)
                .sum();
    }

    private int settleChunkAtomically(List<Transfer> chunk) {
        try {
            List<Transfer> committed = settleInOneTransaction(chunk);
            committed.forEach(journal::settlementOutcome);
            return committed.size();
        } catch (ConcurrentModification _) {
            journal.settlementRolledBack(chunk.size());
            return 0;
        }
    }

    private List<Transfer> settleInOneTransaction(List<Transfer> chunk) {
        List<Transfer> outcomes = new ArrayList<>(chunk.size());
        unitOfWork.run(() -> chunk.forEach(approved -> outcomes.add(settle(approved))));
        return outcomes;
    }

    private Transfer settle(Transfer approved) {
        TransferOrder order = approved.order();
        try {
            accounts.move(order.amount(), order.sourceAccountId(), order.targetAccountId());
            return transfers.save(approved.settle());
        } catch (InsufficientFunds _) {
            return transfers.save(approved.reject("insufficient funds at settlement"));
        }
    }
}
