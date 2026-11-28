package com.codigosintetico.llmport.transfer.infrastructure.retrofit;

import com.codigosintetico.llmport.transfer.application.CounterpartyDirectory;
import java.time.Duration;
import okhttp3.OkHttpClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import retrofit2.Retrofit;

/**
 * Off unless transfer.counterparty.base-url is set, so nothing changes for anyone who does not ask for it.
 */
@Configuration
@ConditionalOnProperty("transfer.counterparty.base-url")
class CounterpartyRetrofitConfig {

    @Bean
    CounterpartyDirectory counterpartyDirectory(CounterpartyProperties properties) {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(properties.baseUrl())
                .client(httpClient())
                .build();
        return new RetrofitCounterpartyDirectory(retrofit.create(CounterpartyApi.class));
    }

    private static OkHttpClient httpClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(2))
                .readTimeout(Duration.ofSeconds(3))
                .callTimeout(Duration.ofSeconds(5))
                .build();
    }

    @org.springframework.boot.context.properties.ConfigurationProperties("transfer.counterparty")
    record CounterpartyProperties(String baseUrl) {
    }
}
