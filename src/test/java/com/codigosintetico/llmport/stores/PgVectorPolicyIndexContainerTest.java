package com.codigosintetico.llmport.stores;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import com.codigosintetico.llmport.policy.infrastructure.embedding.HashingEmbedder;
import com.codigosintetico.llmport.policy.infrastructure.index.PgVectorPolicyIndex;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {"llm.chain=fake", "storage.policy-index=pgvector", "policy.embedding-dimensions=64"})
class PgVectorPolicyIndexContainerTest {

    private static final List<PolicyClause> CLAUSES = List.of(
            new PolicyClause("POL-01", "Structuring", "Several transfers just below the review threshold."),
            new PolicyClause("POL-06", "Unknown counterpart", "The target account holder cannot be identified."));

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactions;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void sto1_theNearestClauseComesFromPgVectorByCosineDistance() {
        PolicyService policies = new PolicyService(
                () -> CLAUSES, new HashingEmbedder(64), new PgVectorPolicyIndex(entityManager, transactions, 64), 1);
        policies.indexCatalog();
        policies.indexCatalog();

        assertThat(policies.relevantTo("the holder of the target account cannot be identified"))
                .extracting(PolicyClause::id).containsExactly("POL-06");
    }
}
