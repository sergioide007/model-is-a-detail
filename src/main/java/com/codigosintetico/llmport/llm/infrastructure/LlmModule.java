package com.codigosintetico.llmport.llm.infrastructure;

import com.codigosintetico.llmport.llm.application.LlmGateway;
import com.codigosintetico.llmport.llm.application.ProviderChain;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
class LlmModule {

    private static final Logger LOG = LoggerFactory.getLogger("llm.provider");

    @Bean
    LlmGateway llmGateway(LlmProperties properties) {
        ProviderFactory factory = new ProviderFactory(properties.providers(), () -> httpClientFor(properties));
        List<LlmProvider> chain = properties.chain().stream()
                .map(factory::providerNamed).<LlmProvider>map(ObservedProvider::new).toList();
        LOG.atInfo().setMessage("llm.chain").addKeyValue("providers", String.join(",", properties.chain())).log();
        return new ProviderChain(chain);
    }

    private static RestClient.Builder httpClientFor(LlmProperties properties) {
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory();
        requests.setReadTimeout(properties.timeout());
        return RestClient.builder().requestFactory(requests);
    }
}
