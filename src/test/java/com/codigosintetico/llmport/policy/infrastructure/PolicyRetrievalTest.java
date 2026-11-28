package com.codigosintetico.llmport.policy.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import com.codigosintetico.llmport.policy.infrastructure.embedding.HashingEmbedder;
import com.codigosintetico.llmport.policy.infrastructure.index.InMemoryPolicyIndex;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PolicyRetrievalTest {

    private final PolicyService policies = new PolicyService(
            new ClasspathPolicyCatalog(JsonMapper.builder().build()), new HashingEmbedder(256),
            new InMemoryPolicyIndex(), 3);

    @Test
    void rag1_theWholeCatalogIsIndexed() {
        assertThat(policies.indexCatalog()).isEqualTo(7);
    }

    @Test
    void rag2_onlyTheNearestClausesAreRetrievedForASituation() {
        policies.indexCatalog();

        assertThat(policies.relevantTo("Several transfers within 24 hours just below the review threshold"))
                .hasSize(3).extracting(PolicyClause::id).contains("POL-01");
    }

    @Test
    void rag2_aDifferentSituationRetrievesADifferentClause() {
        policies.indexCatalog();

        assertThat(policies.relevantTo("The target account holder cannot be identified"))
                .extracting(PolicyClause::id).first().isEqualTo("POL-06");
    }
}
