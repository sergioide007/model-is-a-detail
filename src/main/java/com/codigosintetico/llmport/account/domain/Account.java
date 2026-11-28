package com.codigosintetico.llmport.account.domain;

import com.codigosintetico.llmport.shared.domain.Money;

public record Account(String id, String holder, String owner, Money balance, long version) {

    public static Account open(String id, String holder, String owner, Money openingBalance) {
        return new Account(id, holder, owner, openingBalance, 0);
    }

    public boolean isOwnedBy(String callerId) {
        return owner.equals(callerId);
    }

    public Account debit(Money amount) {
        if (balance.isLessThan(amount)) {
            throw new InsufficientFunds(id);
        }
        return new Account(id, holder, owner, balance.minus(amount), version);
    }

    public Account credit(Money amount) {
        return new Account(id, holder, owner, balance.plus(amount), version);
    }
}
