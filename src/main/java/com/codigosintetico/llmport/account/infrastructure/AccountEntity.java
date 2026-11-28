package com.codigosintetico.llmport.account.infrastructure;

import com.codigosintetico.llmport.account.domain.Account;
import com.codigosintetico.llmport.shared.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

@Entity
@Table(name = "accounts")
class AccountEntity {

    @Id
    @Column(length = 64, nullable = false)
    private String id;

    @Column(length = 120, nullable = false)
    private String holder;

    @Column(length = 64, nullable = false)
    private String owner;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal balance;

    @Column(length = 3, nullable = false)
    private String currency;

    @Version
    @Column(nullable = false)
    private Long version;

    protected AccountEntity() {
    }

    static AccountEntity forInsert(Account account) {
        return copyFields(account, null);
    }

    static AccountEntity forUpdate(Account account) {
        return copyFields(account, account.version());
    }

    private static AccountEntity copyFields(Account account, Long version) {
        AccountEntity entity = new AccountEntity();
        entity.id = account.id();
        entity.holder = account.holder();
        entity.owner = account.owner();
        entity.balance = account.balance().amount();
        entity.currency = account.balance().currency();
        entity.version = version;
        return entity;
    }

    Account toDomain() {
        return new Account(id, holder, owner, new Money(balance, currency), version);
    }
}
