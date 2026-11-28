package com.codigosintetico.llmport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.codigosintetico.llmport.support.TestTokens;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {"llm.chain=fake", "transfer.screening-poll-interval=100ms"})
class TransferFlowHttpTest {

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
    void aLowTransferIsAcceptedScreenedByTheWorkerAndSettledByTheBatch() {
        BigDecimal shopBefore = balanceOf("PE-002");
        String key = UUID.randomUUID().toString();

        ResponseEntity<JsonNode> accepted = requestTransfer(key, "PE-001", "PE-002", "500.00");
        String id = accepted.getBody().path("id").asString();

        assertThat(accepted.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(requestTransfer(key, "PE-001", "PE-002", "500.00").getBody().path("id").asString()).isEqualTo(id);
        awaitStatus(id, "APPROVED");
        assertThat(balanceOf("PE-002")).isEqualByComparingTo(shopBefore);

        post("/settlements", Map.of());

        assertThat(statusOf(id)).isEqualTo("SETTLED");
        assertThat(balanceOf("PE-002")).isEqualByComparingTo(shopBefore.add(new BigDecimal("500.00")));
        JsonNode screening = get("/screenings/" + id).getBody();
        assertThat(screening.path("promptReference").asString()).isEqualTo("transfer-screening@1.0.0");
        assertThat(screening.path("answeredBy").asString()).isEqualTo("fake");
        assertThat(screening.path("policyClauseIds").size()).isEqualTo(3);
        assertThat(get("/usage/summary").getBody().path("calls").asInt()).isPositive();
    }

    @Test
    void aHighTransferWaitsForAHumanEvenWhenTheModelSaysClear() {
        String id = requestTransfer(UUID.randomUUID().toString(), "PE-001", "PE-002", "15000.00")
                .getBody().path("id").asString();
        awaitStatus(id, "HELD");

        post("/settlements", Map.of());
        assertThat(statusOf(id)).isEqualTo("HELD");

        post("/transfers/" + id + "/release", Map.of("reviewer", "ana.torres"));
        post("/settlements", Map.of());

        assertThat(statusOf(id)).isEqualTo("SETTLED");
    }

    @Test
    void errorsAreProblemDetails() {
        ResponseEntity<JsonNode> missing = get("/transfers/does-not-exist");
        ResponseEntity<JsonNode> invalid = requestTransfer("k", "PE-001", "PE-001", "10.00");
        String approved = requestTransfer(UUID.randomUUID().toString(), "PE-001", "PE-003", "1.00")
                .getBody().path("id").asString();
        awaitStatus(approved, "APPROVED");
        ResponseEntity<JsonNode> conflict = post("/transfers/" + approved + "/release", Map.of("reviewer", "x"));

        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(missing.getBody().path("detail").asString()).contains("does-not-exist");
        assertThat(invalid.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    private ResponseEntity<JsonNode> requestTransfer(String key, String source, String target, String amount) {
        Map<String, String> body = Map.of(
                "sourceAccountId", source, "targetAccountId", target, "amount", amount, "currency", "PEN");
        return bank.post().uri("/transfers").header("Idempotency-Key", key)
                .header("Authorization", "Bearer " + TestTokens.ownerOf(source)).body(body)
                .retrieve().toEntity(JsonNode.class);
    }

    private ResponseEntity<JsonNode> post(String path, Map<String, String> body) {
        return bank.post().uri(path).header("Authorization", "Bearer " + TestTokens.staff()).body(body).retrieve().toEntity(JsonNode.class);
    }

    private ResponseEntity<JsonNode> get(String path) {
        return bank.get().uri(path).header("Authorization", "Bearer " + TestTokens.staff()).retrieve().toEntity(JsonNode.class);
    }

    private String statusOf(String transferId) {
        return get("/transfers/" + transferId).getBody().path("status").asString();
    }

    private BigDecimal balanceOf(String accountId) {
        return get("/accounts/" + accountId).getBody().path("balance").path("amount").decimalValue();
    }

    private void awaitStatus(String transferId, String status) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(statusOf(transferId)).isEqualTo(status));
    }
}
