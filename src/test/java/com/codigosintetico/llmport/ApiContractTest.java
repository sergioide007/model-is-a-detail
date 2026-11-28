package com.codigosintetico.llmport;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "llm.chain=fake")
class ApiContractTest {

    private static final Path PUBLISHED = Files.exists(Path.of("docs", "api", "openapi.json"))
            ? Path.of("docs", "api", "openapi.json")
            : Path.of("..", "docs", "api", "openapi.json");
    private static final ObjectMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    @LocalServerPort
    private int port;

    @Test
    void api1_theCommittedContractIsTheOneTheCodeProduces() throws IOException {
        JsonNode generated = generatedContract();
        if (Boolean.getBoolean("openapi.update")) {
            Files.createDirectories(PUBLISHED.getParent());
            Files.writeString(PUBLISHED, JSON.writeValueAsString(generated) + System.lineSeparator());
        }

        assertThat(JSON.readTree(Files.readString(PUBLISHED)))
                .as("docs/api/openapi.json is stale: run ./mvnw test -Dtest=ApiContractTest -Dopenapi.update=true")
                .isEqualTo(generated);
    }

    @Test
    void api2_everyOperationHasASummaryAndATag() {
        JsonNode paths = generatedContract().path("paths");

        paths.properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            assertThat(operation.getValue().path("summary").asString()).as(path.getKey()).isNotBlank();
            assertThat(operation.getValue().path("tags").size()).as(path.getKey()).isEqualTo(1);
        }));
    }

    @Test
    void api4_everyOperationIsAStepOfTheWalkthroughAndEveryStepIsDescribed() {
        JsonNode contract = generatedContract();
        List<String> steps = contract.path("tags").valueStream().map(tag -> tag.path("name").asString()).toList();

        assertThat(steps).isSortedAccordingTo(String::compareTo).allMatch(step -> step.matches("\\d\\. .+"));
        contract.path("tags").forEach(tag -> assertThat(tag.path("description").asString()).isNotBlank());
        contract.path("paths").properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            assertThat(steps).as(path.getKey()).contains(operation.getValue().path("tags").get(0).asString());
            assertThat(operation.getValue().path("description").asString()).as(path.getKey()).contains("**Try it.**");
        }));
    }

    private JsonNode generatedContract() {
        JsonNode contract = RestClient.create("http://localhost:" + port).get().uri("/v3/api-docs")
                .retrieve().body(JsonNode.class);
        ((ObjectNode) contract).remove("servers");
        return contract;
    }
}
