package com.codigosintetico.llmport.transfer.application;

/** The directory could not answer. The use case decides what that means; for money, the safe reading is "do not proceed". */
public class CounterpartyDirectoryUnavailable extends RuntimeException {

    public CounterpartyDirectoryUnavailable(String message) {
        super(message);
    }

    public CounterpartyDirectoryUnavailable(String message, Throwable cause) {
        super(message, cause);
    }
}
