package com.codigosintetico.llmport.transfer.domain;

import com.codigosintetico.llmport.shared.domain.Conflict;

public class IllegalTransition extends Conflict {

    public IllegalTransition(Transfer transfer, TransferStatus next) {
        super("transfer " + transfer.id() + " is " + transfer.status() + " and cannot become " + next);
    }
}
