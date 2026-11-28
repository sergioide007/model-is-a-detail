package com.codigosintetico.llmport.shared.infrastructure;

import com.codigosintetico.llmport.shared.application.UnitOfWork;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class TransactionalUnitOfWork implements UnitOfWork {

    private final TransactionTemplate transactions;

    TransactionalUnitOfWork(TransactionTemplate transactions) {
        this.transactions = transactions;
    }

    @Override
    public void run(Runnable work) {
        transactions.executeWithoutResult(_ -> work.run());
    }
}
