package com.codigosintetico.llmport.stores;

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
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {"llm.chain=fake",
        "transfer.screening-poll-interval=100ms", "storage.transfer-feed=redis", "transfer.follow.reconcile-every=1h"})
class RedisFeedHttpContainerTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry properties) {
        properties.add("spring.data.redis.host", REDIS::getHost);
        properties.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Test
    void str5_withTheRedisFeedTheFollowerIsToldOfTheRejectionThroughPubSubAlone() throws Exception {
        String id = requestTransfer();
        await().atMost(Duration.ofSeconds(10)).until(() -> send(get("/transfers/" + id, analyst("ana.torres"))).contains("HELD"));
        CompletableFuture<HttpResponse<String>> stream =
                http.sendAsync(get("/transfers/" + id + "/events", customer("rosa")), BodyHandlers.ofString());

        Thread.sleep(300);
        send(HttpRequest.newBuilder(uri("/transfers/" + id + "/reject")).POST(HttpRequest.BodyPublishers.noBody())
                .header("Authorization", "Bearer " + analyst("ana.torres")).build());

        assertThat(stream.get(10, TimeUnit.SECONDS).body()).contains("\"status\":\"HELD\"", "\"status\":\"REJECTED\"");
    }

    private String requestTransfer() throws Exception {
        String order = "{\"sourceAccountId\":\"PE-001\",\"targetAccountId\":\"PE-002\",\"amount\":10500,\"currency\":\"PEN\"}";
        HttpRequest request = HttpRequest.newBuilder(uri("/transfers")).POST(HttpRequest.BodyPublishers.ofString(order))
                .header("Authorization", "Bearer " + customer("rosa")).header("Content-Type", "application/json")
                .header("Idempotency-Key", UUID.randomUUID().toString()).build();
        return send(request).replaceAll("(?s).*\"id\":\"([^\"]+)\".*", "$1");
    }

    private HttpRequest get(String path, String token) {
        return HttpRequest.newBuilder(uri(path)).header("Authorization", "Bearer " + token).build();
    }

    private String send(HttpRequest request) throws Exception {
        return http.send(request, BodyHandlers.ofString()).body();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
