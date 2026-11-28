package com.codigosintetico.llmport.usage.domain;

public class BudgetExhausted extends RuntimeException {

    public BudgetExhausted(String why) {
        super(why);
    }
}
