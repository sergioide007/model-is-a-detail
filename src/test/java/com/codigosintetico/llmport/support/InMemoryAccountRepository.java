package com.codigosintetico.llmport.support;

import com.codigosintetico.llmport.account.domain.Account;
import com.codigosintetico.llmport.account.domain.AccountRepository;
import com.codigosintetico.llmport.shared.domain.ConcurrentModification;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryAccountRepository implements AccountRepository {

    private final Map<String, Account> accountsById = new ConcurrentHashMap<>();

    @Override
    public Optional<Account> findById(String id) {
        return Optional.ofNullable(accountsById.get(id));
    }

    @Override
    public void add(Account account) {
        accountsById.put(account.id(), account);
    }

    @Override
    public synchronized void save(Account account) {
        if (accountsById.get(account.id()).version() != account.version()) {
            throw new ConcurrentModification("account " + account.id());
        }
        accountsById.put(account.id(),
                new Account(account.id(), account.holder(), account.owner(), account.balance(), account.version() + 1));
    }
}
