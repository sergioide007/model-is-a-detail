package com.codigosintetico.llmport.llm.infrastructure.adapters.provider.anthropic;

import com.codigosintetico.llmport.llm.application.dto.LlmError;
import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.application.dto.LlmRequest;
import com.codigosintetico.llmport.llm.application.ports.out.LlmPort;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.domain.model.StopReason;
import com.codigosintetico.llmport.llm.domain.model.ToolCall;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

public final class AnthropicLlmAdapter implements LlmPort {

    private static final String API_VERSION = "2023-06-01";
    private final RestClient client;
    private final String apiKey;
    private final Map<TaskTier, String> models;

    public AnthropicLlmAdapter(RestClient.Builder http, String baseUrl, String apiKey, Map<TaskTier, String> models) {
        this.client = http.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.models = Map.copyOf(models);
    }

    @Override
    public LlmExecutionResult execute(LlmRequest request) {
        try {
            JsonNode body = postMessage(request);
            return mapSuccess(body);
        } catch (RestClientResponseException ex) {
            return new LlmExecutionResult.Failure(mapHttpError(ex.getStatusCode().value()));
        } catch (RestClientException ex) {
            return new LlmExecutionResult.Failure(LlmError.transientError("ANTHROPIC_IO", ex.getMessage()));
        }
    }

    private JsonNode postMessage(LlmRequest request) {
        String model = models.getOrDefault(request.tier(), "claude-sonnet-4-20250514");
        Map<String, Object> payload = Map.of(
                "model", model, "max_tokens", 1024, "system", request.systemPrompt(),
                "messages", List.of(Map.of("role", "user", "content", request.formattedUserContext())));
        return client.post().uri("/messages")
                .header("x-api-key", apiKey).header("anthropic-version", API_VERSION)
                .body(payload).retrieve().body(JsonNode.class);
    }

    private static LlmExecutionResult.Success mapSuccess(JsonNode body) {
        StopReason stopReason = mapStopReason(body.path("stop_reason").asString("end_turn"));
        List<ToolCall> toolCalls = extractToolCalls(body.path("content"));
        String text = extractText(body.path("content"));
        JsonNode usage = body.path("usage");
        TokenUsage tokens = new TokenUsage(usage.path("input_tokens").asInt(0), usage.path("output_tokens").asInt(0));
        return new LlmExecutionResult.Success(text, stopReason, toolCalls, tokens);
    }

    private static StopReason mapStopReason(String raw) {
        return switch (raw) {
            case "tool_use" -> StopReason.TOOL_USE;
            case "max_tokens" -> StopReason.MAX_TOKENS;
            default -> StopReason.END_TURN;
        };
    }

    private static String extractText(JsonNode content) {
        for (JsonNode block : content) {
            if ("text".equals(block.path("type").asString())) {
                return block.path("text").asString("");
            }
        }
        return "";
    }

    private static List<ToolCall> extractToolCalls(JsonNode content) {
        List<ToolCall> calls = new ArrayList<>();
        for (JsonNode block : content) {
            if ("tool_use".equals(block.path("type").asString())) {
                calls.add(new ToolCall(block.path("id").asString("call-0"),
                        block.path("name").asString("unknown"), Map.of()));
            }
        }
        return calls;
    }

    private static LlmError mapHttpError(int status) {
        if (status == 401 || status == 403) {
            return LlmError.permissionError("ANTHROPIC_" + status, "Authentication or permission error");
        }
        if (status == 400 || status == 422) {
            return LlmError.validationError("ANTHROPIC_" + status, "Invalid request payload");
        }
        return LlmError.transientError("ANTHROPIC_" + status, "Upstream provider unavailable");
    }
}
