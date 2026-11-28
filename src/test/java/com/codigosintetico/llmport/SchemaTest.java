package com.codigosintetico.llmport;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "llm.chain=fake")
class SchemaTest {

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void sto2_liquibaseMigratesTheSchemaAndIndexesAndJpaValidates() {
        List<String> indexes = entityManager
                .createNativeQuery("SELECT LOWER(INDEX_NAME) FROM INFORMATION_SCHEMA.INDEXES", String.class)
                .getResultList();
        String database = (String) entityManager.createNativeQuery("SELECT DATABASE()").getSingleResult();
        Number changeSets = (Number) entityManager
                .createNativeQuery("SELECT COUNT(*) FROM DATABASECHANGELOG")
                .getSingleResult();

        assertThat(database).as("spring.datasource.url is applied").isEqualToIgnoringCase("bank");
        assertThat(changeSets.intValue()).isGreaterThanOrEqualTo(4);
        assertThat(indexes).contains("transfers_by_status", "transfers_by_source", "llm_calls_by_time");
    }
}
