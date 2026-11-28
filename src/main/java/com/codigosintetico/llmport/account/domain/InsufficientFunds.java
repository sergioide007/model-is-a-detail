package com.codigosintetico.llmport.account.domain;

public class InsufficientFunds extends RuntimeException {

    public InsufficientFunds(String accountId) {
        super("account " + accountId + " has insufficient funds");
    }
}
