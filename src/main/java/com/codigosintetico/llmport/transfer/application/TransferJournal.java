package com.codigosintetico.llmport.transfer.application;

import com.codigosintetico.llmport.transfer.domain.Transfer;
import java.util.function.Supplier;

public interface TransferJournal {

    void received(Transfer transfer);

    void receivedAgain(Transfer transfer);

    <T> T tracing(Transfer transfer, Supplier<T> work);

    void screened(Transfer transfer);

    void screeningFailed(Transfer transfer, RuntimeException failure);

    void settlementOutcome(Transfer transfer);

    void settlementRolledBack(int transfers);

    void reviewedBy(String reviewer, Transfer transfer);
}
