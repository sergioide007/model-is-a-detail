package com.codigosintetico.llmport.shared.infrastructure;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class OpenApiConfiguration {

    private static final String PROBLEM = "ProblemDetail";
    private static final String BEARER = "bearer";

    @Bean
    OpenAPI screenedTransfersApi() {
        return new OpenAPI().info(new Info().title("Screened transfers API").version("2.2.0")
                .description("Bank transfers screened by a language model. The model drafts, the rules decide. "
                        + "Every operation needs an OAuth2 access token (Keycloak realm bank)."))
                .components(problemComponents().addSecuritySchemes(BEARER, bearerScheme()))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    @Bean
    OpenApiCustomizer guidedWalkthrough(JsonMapper json) {
        return ApiWalkthrough.fromClasspath(json, "/openapi/walkthrough.json");
    }

    @Bean
    OpenApiCustomizer everyOperationCanBeRefused() {
        return api -> api.getPaths().values()
                .forEach(path -> path.readOperations().forEach(OpenApiConfiguration::refusable));
    }

    private static void refusable(Operation operation) {
        operation.getResponses()
                .addApiResponse("401", new ApiResponse().$ref("#/components/responses/Unauthorized"))
                .addApiResponse("403", new ApiResponse().$ref("#/components/responses/Forbidden"));
    }

    private static SecurityScheme bearerScheme() {
        return new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                .description("Access token with realm roles customer, compliance_analyst or operations");
    }

    private static Components problemComponents() {
        return new Components().addSchemas(PROBLEM, problemSchema())
                .addResponses("NotFound", problemResponse("The resource does not exist or is not the caller's"))
                .addResponses("Conflict", problemResponse("The state of the resource does not allow it"))
                .addResponses("Unprocessable", problemResponse("The request breaks a business rule"))
                .addResponses("Unauthorized", problemResponse("No token, or an invalid, expired or foreign one"))
                .addResponses("Forbidden", problemResponse("The token does not grant this operation"));
    }

    private static Schema<?> problemSchema() {
        return new ObjectSchema().addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema()).addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema());
    }

    private static ApiResponse problemResponse(String description) {
        MediaType problem = new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM));
        return new ApiResponse().description(description)
                .content(new Content().addMediaType("application/problem+json", problem));
    }
}
