package com.codigosintetico.llmport.shared.infrastructure;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.tags.Tag;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springdoc.core.customizers.OpenApiCustomizer;
import tools.jackson.databind.json.JsonMapper;

final class ApiWalkthrough implements OpenApiCustomizer {

    private final Walkthrough walkthrough;

    private ApiWalkthrough(Walkthrough walkthrough) {
        this.walkthrough = walkthrough;
    }

    static ApiWalkthrough fromClasspath(JsonMapper json, String location) {
        InputStream file = Objects.requireNonNull(ApiWalkthrough.class.getResourceAsStream(location), location);
        return new ApiWalkthrough(json.readValue(file, Walkthrough.class));
    }

    @Override
    public void customise(OpenAPI api) {
        api.getInfo().setDescription(api.getInfo().getDescription() + String.join("\n", walkthrough.introduction()));
        api.setTags(walkthrough.steps().stream().map(Step::toTag).toList());
        walkthrough.steps().forEach(step -> step.operations().forEach(guide -> guide.applyTo(api, step.name())));
    }

    private record Walkthrough(List<String> introduction, List<Step> steps) {
    }

    private record Step(String name, String description, List<Guide> operations) {

        Tag toTag() {
            return new Tag().name(name).description(description);
        }
    }

    private record Sample(String summary, Object value) {

        Example toExample() {
            return new Example().summary(summary).value(value);
        }
    }

    private record Guide(String route, String tryIt, Map<String, Sample> examples, Map<String, String> parameters) {

        Guide {
            examples = Objects.requireNonNullElse(examples, Map.of());
            parameters = Objects.requireNonNullElse(parameters, Map.of());
        }

        void applyTo(OpenAPI api, String step) {
            Operation operation = operationIn(api);
            operation.setTags(List.of(step));
            operation.setDescription(Objects.requireNonNullElse(operation.getDescription(), "")
                    + "\n\n**Try it.** " + tryIt);
            examples.forEach((name, sample) -> bodyOf(operation).addExamples(name, sample.toExample()));
            Objects.requireNonNullElse(operation.getParameters(), List.<Parameter>of()).stream()
                    .filter(parameter -> parameters.containsKey(parameter.getName()))
                    .forEach(parameter -> parameter.setExample(parameters.get(parameter.getName())));
        }

        private Operation operationIn(OpenAPI api) {
            String[] methodAndPath = route.split(" ", 2);
            return Optional.ofNullable(api.getPaths().get(methodAndPath[1]))
                    .map(path -> path.readOperationsMap().get(PathItem.HttpMethod.valueOf(methodAndPath[0])))
                    .orElseThrow(() -> new IllegalStateException("The walkthrough names an unknown route: " + route));
        }

        private static io.swagger.v3.oas.models.media.MediaType bodyOf(Operation operation) {
            return operation.getRequestBody().getContent().get("application/json");
        }
    }
}
