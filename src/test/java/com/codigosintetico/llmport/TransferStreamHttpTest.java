package com.codigosintetico.llmport;

import static com.codigosintetico.llmport.support.TestTokens.analyst;
import static com.codigosintetico.llmport.support.TestTokens.customer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {"llm.chain=fake", "transfer.screening-poll-interval=100ms", "transfer.follow.reconcile-every=1h"})
class TransferStreamHttpTest {

    private static final Pattern STATUS = Pattern.compile("\"status\":\"(\\w+)\"");

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Test
    void str1_theCustomerWatchesTheirTransferLiveUntilItReachesAFinalStatus() throws Exception {
        String id = requestTransfer("10500.00");
        CompletableFuture<HttpResponse<String>> stream =
                http.sendAsync(get("/transfers/" + id + "/events", customer("rosa")), BodyHandlers.ofString());
        await().atMost(Duration.ofSeconds(10)).until(() -> body(get("/transfers/" + id, analyst("ana.torres"))).contains("HELD"));

        send(HttpRequest.newBuilder(uri("/transfers/" + id + "/reject")).POST(HttpRequest.BodyPublishers.noBody())
                .header("Authorization", "Bearer " + analyst("ana.torres")).build());
        HttpResponse<String> events = stream.get(10, TimeUnit.SECONDS);

        assertThat(events.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("text/event-stream"));
        assertThat(statuses(events.body())).endsWith("HELD", "REJECTED").doesNotHaveDuplicates();
        assertThat(events.body()).contains("event:status");
    }

    @Test
    void str2_waitingForTheDecisionAnswersOnceScreeningHasDecided() throws Exception {
        String id = requestTransfer("10.00");

        HttpResponse<String> decided = send(get("/transfers/" + id + "/decision?waitSeconds=10", customer("rosa")));

        assertThat(decided.statusCode()).isEqualTo(200);
        assertThat(statuses(decided.body())).singleElement().isNotIn("RECEIVED", "SCREENING");
    }

    @Test
    void str3_theStreamChecksOwnershipAndTokensLikeAnyRead() throws Exception {
        String id = requestTransfer("10.00");

        assertThat(send(get("/transfers/" + id + "/events", customer("luis"))).statusCode()).isEqualTo(404);
        assertThat(send(get("/transfers/" + id + "/decision", customer("luis"))).statusCode()).isEqualTo(404);
        assertThat(send(HttpRequest.newBuilder(uri("/transfers/" + id + "/events")).build()).statusCode()).isEqualTo(401);
    }

    private String requestTransfer(String amount) throws Exception {
        String order = "{\"sourceAccountId\":\"PE-001\",\"targetAccountId\":\"PE-002\",\"amount\":" + amount
                + ",\"currency\":\"PEN\"}";
        HttpRequest request = HttpRequest.newBuilder(uri("/transfers")).POST(HttpRequest.BodyPublishers.ofString(order))
                .header("Authorization", "Bearer " + customer("rosa")).header("Content-Type", "application/json")
                .header("Idempotency-Key", UUID.randomUUID().toString()).build();
        String body = send(request).body();
        return body.replaceAll("(?s).*\"id\":\"([^\"]+)\".*", "$1");
    }

    private HttpRequest get(String path, String token) {
        return HttpRequest.newBuilder(uri(path)).header("Authorization", "Bearer " + token).build();
    }

    private String body(HttpRequest request) throws Exception {
        return send(request).body();
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return http.send(request, BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static List<String> statuses(String body) {
        return STATUS.matcher(body).results().map(match -> match.group(1)).toList();
    }
}
