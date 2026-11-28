package com.codigosintetico.llmport.transfer.infrastructure.retrofit;

import com.codigosintetico.llmport.transfer.application.CounterpartyDirectory;
import com.codigosintetico.llmport.transfer.application.CounterpartyDirectoryUnavailable;
import java.io.IOException;
import java.util.Optional;
import retrofit2.Response;

/** Driven adapter: translates the application's question into an HTTP call and their answer into the application's types. */
final class RetrofitCounterpartyDirectory implements CounterpartyDirectory {

    private final CounterpartyApi api;

    RetrofitCounterpartyDirectory(CounterpartyApi api) {
        this.api = api;
    }

    @Override
    public Optional<Counterparty> lookup(String accountId) {
        try {
            return translate(api.holderOf(accountId).execute());
        } catch (IOException failure) {
            throw new CounterpartyDirectoryUnavailable("directory unreachable", failure);
        }
    }

    private static Optional<Counterparty> translate(Response<CounterpartyApi.HolderDto> response) {
        if (response.code() == 404) {
            return Optional.empty();
        }
        if (!response.isSuccessful() || response.body() == null) {
            throw new CounterpartyDirectoryUnavailable("directory answered HTTP " + response.code());
        }
        return Optional.of(toDomain(response.body()));
    }

    private static Counterparty toDomain(CounterpartyApi.HolderDto dto) {
        return new Counterparty(dto.account(), dto.name(), dto.bank(), "ACTIVE".equalsIgnoreCase(dto.status()));
    }
}
