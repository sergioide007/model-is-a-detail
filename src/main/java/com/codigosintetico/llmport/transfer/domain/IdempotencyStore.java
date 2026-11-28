package com.codigosintetico.llmport.transfer.domain;

public interface IdempotencyStore {

    String transferIdOwning(String idempotencyKey, String candidateTransferId);
}
