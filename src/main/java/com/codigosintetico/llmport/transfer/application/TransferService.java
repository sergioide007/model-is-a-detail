package com.codigosintetico.llmport.transfer.application;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.shared.domain.NotFound;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferRepository;

public final class TransferService {

    private final TransferRepository transfers;
    private final AccountService accounts;
    private final TransferJournal journal;

    public TransferService(TransferRepository transfers, AccountService accounts, TransferJournal journal) {
        this.transfers = transfers;
        this.accounts = accounts;
        this.journal = journal;
    }

    public Transfer find(String id) {
        return transfers.findById(id).orElseThrow(() -> new NotFound("transfer", id));
    }

    public Transfer findFor(Caller caller, String id) {
        Transfer transfer = find(id);
        if (!accounts.canSee(caller, transfer.order().sourceAccountId())) {
            throw new NotFound("transfer", id);
        }
        return transfer;
    }

    public Transfer releaseAfterHumanReview(String id, String reviewer) {
        return reviewed(reviewer, find(id).releaseBy(reviewer));
    }

    public Transfer rejectAfterHumanReview(String id, String reviewer) {
        return reviewed(reviewer, find(id).rejectBy(reviewer));
    }

    private Transfer reviewed(String reviewer, Transfer decided) {
        Transfer saved = transfers.save(decided);
        journal.reviewedBy(reviewer, saved);
        return saved;
    }
}
