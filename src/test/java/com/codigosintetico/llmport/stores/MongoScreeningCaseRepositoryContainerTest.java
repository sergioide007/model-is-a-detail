package com.codigosintetico.llmport.stores;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningDecision;
import com.codigosintetico.llmport.screening.domain.ScreeningGround;
import com.codigosintetico.llmport.screening.infrastructure.cases.MongoScreeningCaseRepository;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

@Testcontainers(disabledWithoutDocker = true)
class MongoScreeningCaseRepositoryContainerTest {

    @Container
    private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    @Test
    void sto1_aScreeningCaseIsStoredAsADocumentAndReadBackUnchanged() {
        try (MongoClient mongo = MongoClients.create(MONGO.getConnectionString())) {
            MongoScreeningCaseRepository cases = new MongoScreeningCaseRepository(
                    mongo.getDatabase("bank").getCollection("screening_cases"));
            ScreeningCase held = new ScreeningCase("t-1", ScreeningDecision.HELD, ScreeningGround.FLAGGED_BY_MODEL, "flagged by the model",
                    List.of("POL-01"), "transfer-screening@1.0.0", "nvidia", Instant.parse("2026-11-11T15:00:00Z"));

            cases.save(held);

            assertThat(cases.findByTransferId("t-1")).contains(held);
            assertThat(cases.findByTransferId("t-404")).isEmpty();
        }
    }
}
