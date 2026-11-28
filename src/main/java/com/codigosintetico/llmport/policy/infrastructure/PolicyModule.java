package com.codigosintetico.llmport.policy.infrastructure;

import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.policy.domain.Embedder;
import com.codigosintetico.llmport.policy.domain.PolicyIndex;
import com.codigosintetico.llmport.policy.infrastructure.embedding.HashingEmbedder;
import com.codigosintetico.llmport.policy.infrastructure.embedding.OpenAiCompatibleEmbedder;
import com.codigosintetico.llmport.policy.infrastructure.index.InMemoryPolicyIndex;
import com.codigosintetico.llmport.policy.infrastructure.index.PgVectorPolicyIndex;
import jakarta.persistence.EntityManager;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class PolicyModule {

    @Bean
    PolicyService policyService(JsonMapper json, Embedder embedder, PolicyIndex index, PolicyProperties properties) {
        return new PolicyService(new ClasspathPolicyCatalog(json), embedder, index, properties.clausesPerQuestion());
    }

    @Bean
    ApplicationRunner indexThePolicyCatalogAtStartup(PolicyService policies) {
        return _ -> policies.indexCatalog();
    }

    @Bean
    @ConditionalOnProperty(name = "storage.embedder", havingValue = "hashing", matchIfMissing = true)
    Embedder hashingEmbedder(PolicyProperties properties) {
        return new HashingEmbedder(properties.embeddingDimensions());
    }

    @Bean
    @ConditionalOnProperty(name = "storage.embedder", havingValue = "openai-compatible")
    Embedder openAiCompatibleEmbedder(PolicyProperties properties) {
        return new OpenAiCompatibleEmbedder(properties.embedder(), RestClient.builder());
    }

    @Bean
    @ConditionalOnProperty(name = "storage.policy-index", havingValue = "memory", matchIfMissing = true)
    PolicyIndex inMemoryPolicyIndex() {
        return new InMemoryPolicyIndex();
    }

    @Bean
    @ConditionalOnProperty(name = "storage.policy-index", havingValue = "pgvector")
    PolicyIndex pgVectorPolicyIndex(
            EntityManager entityManager, TransactionTemplate transactions, PolicyProperties properties) {
        return new PgVectorPolicyIndex(entityManager, transactions, properties.embeddingDimensions());
    }
}
