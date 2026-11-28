package com.codigosintetico.llmport.account.infrastructure;

import com.codigosintetico.llmport.account.domain.Account;
import com.codigosintetico.llmport.account.domain.AccountRepository;
import com.codigosintetico.llmport.shared.domain.ConcurrentModification;
import jakarta.persistence.OptimisticLockException;
import java.util.Optional;
import org.springframework.dao.OptimisticLockingFailureException;

final class JpaAccountRepository implements AccountRepository {

    private final SpringDataAccountRepository accounts;

    JpaAccountRepository(SpringDataAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Optional<Account> findById(String id) {
        return accounts.findById(id).map(AccountEntity::toDomain);
    }

    @Override
    public void add(Account account) {
        accounts.saveAndFlush(AccountEntity.forInsert(account));
    }

    @Override
    public void save(Account account) {
        try {
            accounts.saveAndFlush(AccountEntity.forUpdate(account));
        } catch (OptimisticLockingFailureException | OptimisticLockException conflict) {
            throw new ConcurrentModification("account " + account.id());
        }
    }
}
