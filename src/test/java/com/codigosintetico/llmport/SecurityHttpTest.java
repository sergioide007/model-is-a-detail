package com.codigosintetico.llmport;

import static com.codigosintetico.llmport.support.TestTokens.analyst;
import static com.codigosintetico.llmport.support.TestTokens.customer;
import static com.codigosintetico.llmport.support.TestTokens.operations;
import static com.codigosintetico.llmport.support.TestTokens.token;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.codigosintetico.llmport.support.TestTokens;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {"llm.chain=fake", "transfer.screening-poll-interval=100ms"})
class SecurityHttpTest {

    @LocalServerPort
    private int port;

    private RestClient bank;

    @BeforeEach
    void connect() {
        bank = RestClient.builder().baseUrl("http://localhost:" + port)
                .defaultStatusHandler(_ -> true, (_, _) -> { })
                .build();
    }

    static Stream<Arguments> refusedTokens() {
        return Stream.of(
                Arguments.of("no token", null),
                Arguments.of("not a JWT", "garbage"),
                Arguments.of("expired", token("rosa", "customer").expiredAt(Instant.now().minusSeconds(120)).signed()),
                Arguments.of("signed by another key", token("rosa", "customer").signedWith(TestTokens.anotherKey())),
                Arguments.of("from another issuer", token("rosa", "customer").fromIssuer("https://evil.example").signed()),
                Arguments.of("for another audience", token("rosa", "customer").forAudience("another-api").signed()),
                Arguments.of("unsigned, alg none", token("rosa", "customer").unsigned()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedTokens")
    void sec1_aMissingInvalidExpiredOrForeignTokenIsRefusedWith401(String why, String token) {
        ResponseEntity<JsonNode> refused = call(HttpMethod.GET, "/accounts/PE-001", token);

        assertThat(refused.getStatusCode()).as(why).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refused.getHeaders().getFirst("WWW-Authenticate")).startsWith("Bearer");
        assertThat(refused.getBody().path("status").asInt()).isEqualTo(401);
    }

    @Test
    void sec2_aCustomerCannotDoTheWorkOfAnalystsOrOperations() {
        String rosa = customer("rosa");

        assertThat(status(HttpMethod.POST, "/transfers/any/release", rosa)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(HttpMethod.GET, "/screenings/any", rosa)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(HttpMethod.POST, "/settlements", rosa)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(HttpMethod.GET, "/usage/summary", rosa)).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void sec2_staffCannotRequestTransfersAndEachStaffRoleDoesOnlyItsJob() {
        assertThat(requestTransfer(analyst("ana.torres"), "PE-001", "100.00").getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(HttpMethod.GET, "/usage/summary", operations("ops"))).isEqualTo(HttpStatus.OK);
        assertThat(status(HttpMethod.GET, "/usage/summary", analyst("ana.torres"))).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status(HttpMethod.GET, "/policies/search?situation=x", analyst("ana.torres"))).isEqualTo(HttpStatus.OK);
    }

    @Test
    void sec3_aCustomerCannotSendMoneyFromAnAccountThatIsNotTheirs() {
        ResponseEntity<JsonNode> refused = requestTransfer(customer("luis"), "PE-001", "100.00");

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(refused.getBody().path("id").isMissingNode()).isTrue();
    }

    @Test
    void sec3_aCustomerSeesNeitherTheTransfersNorTheAccountsOfSomeoneElse() {
        String id = idOf(requestTransfer(customer("rosa"), "PE-001", "10.00"));

        assertThat(status(HttpMethod.GET, "/transfers/" + id, customer("luis"))).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(status(HttpMethod.GET, "/accounts/PE-001", customer("luis"))).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(status(HttpMethod.GET, "/transfers/" + id, customer("rosa"))).isEqualTo(HttpStatus.OK);
        assertThat(status(HttpMethod.GET, "/transfers/" + id, analyst("ana.torres"))).isEqualTo(HttpStatus.OK);
    }

    @Test
    void sec4_theReviewerRecordedIsTheAuthenticatedAnalystNotWhatTheRequestSays() {
        String id = idOf(requestTransfer(customer("rosa"), "PE-001", "15000.00"));
        await().atMost(Duration.ofSeconds(10)).until(() -> "HELD".equals(statusOf(id)));

        JsonNode rejected = bank.post().uri("/transfers/" + id + "/reject")
                .header("Authorization", "Bearer " + analyst("ana.torres")).body(Map.of("reviewer", "someone.else"))
                .retrieve().body(JsonNode.class);

        assertThat(rejected.path("reason").asString()).isEqualTo("rejected by ana.torres");
    }

    @Test
    void sec5_theSameIdempotencyKeyFromTwoCustomersCreatesTwoTransfers() {
        String key = UUID.randomUUID().toString();

        String rosas = idOf(requestTransfer(customer("rosa"), key, "PE-001", "PE-002"));
        String tornillos = idOf(requestTransfer(customer("tornillo"), key, "PE-002", "PE-001"));

        assertThat(tornillos).isNotEqualTo(rosas);
    }

    @Test
    void sec6_theApiContractIsPublicSoClientsCanDiscoverHowToAuthenticate() {
        assertThat(status(HttpMethod.GET, "/v3/api-docs", null)).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<JsonNode> requestTransfer(String token, String source, String amount) {
        return requestTransfer(token, UUID.randomUUID().toString(), source, "PE-002".equals(source) ? "PE-001" : "PE-002",
                amount);
    }

    private ResponseEntity<JsonNode> requestTransfer(String token, String key, String source, String target) {
        return requestTransfer(token, key, source, target, "1.00");
    }

    private ResponseEntity<JsonNode> requestTransfer(String token, String key, String source, String target, String amount) {
        Map<String, String> body = Map.of("sourceAccountId", source, "targetAccountId", target, "amount", amount,
                "currency", "PEN");
        return bank.post().uri("/transfers").header("Idempotency-Key", key).header("Authorization", "Bearer " + token)
                .body(body).retrieve().toEntity(JsonNode.class);
    }

    private String statusOf(String id) {
        return call(HttpMethod.GET, "/transfers/" + id, analyst("ana.torres")).getBody().path("status").asString();
    }

    private HttpStatus status(HttpMethod method, String path, String token) {
        return HttpStatus.valueOf(call(method, path, token).getStatusCode().value());
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, String token) {
        RestClient.RequestBodySpec request = bank.method(method).uri(path);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return request.retrieve().toEntity(JsonNode.class);
    }

    private static String idOf(ResponseEntity<JsonNode> accepted) {
        return accepted.getBody().path("id").asString();
    }
}
