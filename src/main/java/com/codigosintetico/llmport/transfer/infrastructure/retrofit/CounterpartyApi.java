package com.codigosintetico.llmport.transfer.infrastructure.retrofit;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;

/** The wire contract of the external web service, exactly as it is. Never leaks beyond this package. */
interface CounterpartyApi {

    @GET("accounts/{id}/holder")
    Call<HolderDto> holderOf(@Path("id") String accountId);

    /** Their JSON, their names. The adapter translates it; the domain never sees this record. */
    record HolderDto(String account, String name, String bank, String status) {
    }
}
