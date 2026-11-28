package com.codigosintetico.llmport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.codigosintetico.llmport.support.TestTokens;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {"llm.chain=fake", "transfer.screening-poll-interval=100ms"})
@ExtendWith(OutputCaptureExtension.class)
class ObservabilityHttpTest {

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
    void obs2_aWholeTransferLeavesItsFactsInTheLogsAndNoPrivateData(CapturedOutput output) {
        String id = requestTransfer("obs2-" + UUID.randomUUID()).getBody().path("id").asString();
        awaitStatus(id, "APPROVED");
        bank.post().uri("/settlements").header("Authorization", "Bearer " + TestTokens.staff()).body(Map.of()).retrieve().toBodilessEntity();

        await().atMost(Duration.ofSeconds(5)).until(() -> output.getOut().contains("transfer.settlement"));
        assertThat(output.getOut())
                .contains("transfer.received", "llm.charged", "screening.decided", "transfer.screened", id, "**-001")
                .doesNotContain("Rosa Quispe", "Ferreteria El Tornillo", "PE-001", "PE-002")
                .doesNotContain("You screen bank transfers", "Consistent with the usual activity");
    }

    @Test
    void obs3_aWellFormedRequestIdIsKeptAndTagsTheLinesOfThatRequest(CapturedOutput output) {
        ResponseEntity<JsonNode> accepted = requestTransfer("req-obs3-" + UUID.randomUUID());
        String id = accepted.getBody().path("id").asString();
        awaitStatus(id, "APPROVED");

        assertThat(accepted.getHeaders().getFirst("X-Request-Id")).startsWith("req-obs3-");
        assertThat(output.getOut()).containsPattern("req-obs3\\|.*transfer\\.received");
        assertThat(output.getOut()).containsPattern(Pattern.quote(id.substring(0, 8)) + ".*llm\\.charged");
    }

    @Test
    void obs3_aMalformedRequestIdIsReplacedSoItCannotForgeLogLines() {
        ResponseEntity<JsonNode> accepted = requestTransfer("forged id with spaces");

        assertThat(accepted.getHeaders().getFirst("X-Request-Id"))
                .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    private ResponseEntity<JsonNode> requestTransfer(String requestId) {
        return bank.post().uri("/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString()).header("X-Request-Id", requestId)
                .header("Authorization", "Bearer " + TestTokens.customer("rosa"))
                .body(Map.of("sourceAccountId", "PE-001", "targetAccountId", "PE-002", "amount", 120, "currency", "PEN"))
                .retrieve().toEntity(JsonNode.class);
    }

    private void awaitStatus(String id, String status) {
        await().atMost(Duration.ofSeconds(10)).until(() ->
                status.equals(bank.get().uri("/transfers/" + id).header("Authorization", "Bearer " + TestTokens.customer("rosa")).retrieve().body(JsonNode.class).path("status").asString()));
    }
}
