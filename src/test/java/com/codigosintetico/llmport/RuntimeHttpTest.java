package com.codigosintetico.llmport;

import static com.codigosintetico.llmport.support.TestTokens.analyst;
import static com.codigosintetico.llmport.support.TestTokens.customer;
import static com.codigosintetico.llmport.support.TestTokens.operations;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "llm.chain=fake")
class RuntimeHttpTest {

    @LocalServerPort
    private int port;

    private RestClient bank;

    @BeforeEach
    void connect() {
        bank = RestClient.builder().baseUrl("http://localhost:" + port)
                .defaultStatusHandler(_ -> true, (_, _) -> { })
                .build();
    }

    @Test
    void run1_operationsReadTheMemoryOfTheInstanceThatAnswers() {
        ResponseEntity<JsonNode> memory = get("/runtime/memory", operations("ops"));

        assertThat(memory.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = memory.getBody();
        assertThat(body.path("processors").asInt()).isPositive();
        assertThat(body.path("heap").path("usedMb").asLong()).isPositive();
        assertThat(body.path("heap").path("maxMb").asLong()).isGreaterThanOrEqualTo(body.path("heap").path("usedMb").asLong());
        assertThat(body.path("nonHeap").path("usedMb").asLong()).isPositive();
    }

    @Test
    void run1_customersAndAnalystsDoNotSeeTheMachine() {
        assertThat(get("/runtime/memory", customer("rosa")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/runtime/memory", analyst("ana.torres")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/actuator/metrics", analyst("ana.torres")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void run4_anOrchestratorProbesHealthWithoutAToken() {
        for (String probe : List.of("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness")) {
            ResponseEntity<JsonNode> health = get(probe, null);

            assertThat(health.getStatusCode()).as(probe).isEqualTo(HttpStatus.OK);
            assertThat(health.getBody().path("status").asString()).as(probe).isEqualTo("UP");
        }
    }

    @Test
    void run4_metricsNeedTheOperationsRole() {
        assertThat(get("/actuator/metrics", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/actuator/metrics/jvm.memory.used", operations("ops")).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<JsonNode> get(String path, String token) {
        RestClient.RequestHeadersSpec<?> request = bank.get().uri(path);
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        return request.retrieve().toEntity(JsonNode.class);
    }
}
