package com.codigosintetico.llmport.account.domain;

import java.util.Optional;

public interface AccountRepository {

    Optional<Account> findById(String id);

    void add(Account account);

    void save(Account account);
}
