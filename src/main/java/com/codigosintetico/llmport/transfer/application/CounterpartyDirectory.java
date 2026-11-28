package com.codigosintetico.llmport.transfer.application;

import java.util.Optional;

/**
 * Outbound port: "who is the holder of this account at another bank?". The application asks in business terms; how it
 * is asked (Retrofit, RestClient, a queue) is an adapter's problem. Pure Java: no framework may appear here.
 */
public interface CounterpartyDirectory {

    /** Empty when the directory does not know the account. Throws {@link CounterpartyDirectoryUnavailable} when it cannot answer. */
    Optional<Counterparty> lookup(String accountId);

    record Counterparty(String accountId, String holderName, String bankCode, boolean active) {
    }
}
