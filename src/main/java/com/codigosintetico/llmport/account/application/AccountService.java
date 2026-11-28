package com.codigosintetico.llmport.account.application;

import com.codigosintetico.llmport.account.domain.Account;
import com.codigosintetico.llmport.account.domain.AccountRepository;
import com.codigosintetico.llmport.shared.application.UnitOfWork;
import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.shared.application.Forbidden;
import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.shared.domain.NotFound;

public final class AccountService {

    private final AccountRepository accounts;
    private final UnitOfWork unitOfWork;

    public AccountService(AccountRepository accounts, UnitOfWork unitOfWork) {
        this.accounts = accounts;
        this.unitOfWork = unitOfWork;
    }

    public Account find(String id) {
        return accounts.findById(id).orElseThrow(() -> new NotFound("account", id));
    }

    public Account findFor(Caller caller, String id) {
        Account account = find(id);
        if (!visibleTo(caller, account)) {
            throw new NotFound("account", id);
        }
        return account;
    }

    public boolean canSee(Caller caller, String accountId) {
        return visibleTo(caller, find(accountId));
    }

    public void requireOwnedBy(Caller caller, String accountId) {
        if (!find(accountId).isOwnedBy(caller.id())) {
            throw new Forbidden("the source account does not belong to the caller");
        }
    }

    public void openIfAbsent(Account account) {
        if (accounts.findById(account.id()).isEmpty()) {
            accounts.add(account);
        }
    }

    public void move(Money amount, String sourceId, String targetId) {
        Account debited = find(sourceId).debit(amount);
        Account credited = find(targetId).credit(amount);
        unitOfWork.run(() -> {
            accounts.save(debited);
            accounts.save(credited);
        });
    }

    private static boolean visibleTo(Caller caller, Account account) {
        return caller.seesEveryAccount() || account.isOwnedBy(caller.id());
    }
}
