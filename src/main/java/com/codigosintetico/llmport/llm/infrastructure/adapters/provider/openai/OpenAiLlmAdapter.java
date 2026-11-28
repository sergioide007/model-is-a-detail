package com.codigosintetico.llmport.llm.infrastructure.adapters.provider.openai;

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

public final class OpenAiLlmAdapter implements LlmPort {

    private final RestClient client;
    private final String apiKey;
    private final Map<TaskTier, String> models;

    public OpenAiLlmAdapter(RestClient.Builder http, String baseUrl, String apiKey, Map<TaskTier, String> models) {
        this.client = http.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.models = Map.copyOf(models);
    }

    @Override
    public LlmExecutionResult execute(LlmRequest request) {
        try {
            JsonNode body = postCompletion(request);
            return mapSuccess(body);
        } catch (RestClientResponseException ex) {
            return new LlmExecutionResult.Failure(mapHttpError(ex.getStatusCode().value()));
        } catch (RestClientException ex) {
            return new LlmExecutionResult.Failure(LlmError.transientError("OPENAI_IO", ex.getMessage()));
        }
    }

    private JsonNode postCompletion(LlmRequest request) {
        String model = models.getOrDefault(request.tier(), "gpt-4o-mini");
        List<Map<String, String>> messages = List.of(
                Map.of("role", "system", "content", request.systemPrompt()),
                Map.of("role", "user", "content", request.formattedUserContext()));
        Map<String, Object> payload = Map.of("model", model, "messages", messages, "temperature", 0);
        return client.post().uri("/chat/completions")
                .headers(headers -> headers.setBearerAuth(apiKey))
                .body(payload).retrieve().body(JsonNode.class);
    }

    private static LlmExecutionResult.Success mapSuccess(JsonNode body) {
        JsonNode choice = body.path("choices").path(0);
        StopReason stopReason = mapFinishReason(choice.path("finish_reason").asString("stop"));
        JsonNode message = choice.path("message");
        List<ToolCall> toolCalls = extractToolCalls(message.path("tool_calls"));
        JsonNode usage = body.path("usage");
        TokenUsage tokens = new TokenUsage(usage.path("prompt_tokens").asInt(0), usage.path("completion_tokens").asInt(0));
        return new LlmExecutionResult.Success(message.path("content").asString(""), stopReason, toolCalls, tokens);
    }

    private static StopReason mapFinishReason(String raw) {
        return switch (raw) {
            case "tool_calls" -> StopReason.TOOL_USE;
            case "length" -> StopReason.MAX_TOKENS;
            default -> StopReason.END_TURN;
        };
    }

    private static List<ToolCall> extractToolCalls(JsonNode toolCallsNode) {
        List<ToolCall> calls = new ArrayList<>();
        for (JsonNode call : toolCallsNode) {
            calls.add(new ToolCall(call.path("id").asString("call-0"),
                    call.path("function").path("name").asString("unknown"), Map.of()));
        }
        return calls;
    }

    private static LlmError mapHttpError(int status) {
        if (status == 401 || status == 403) {
            return LlmError.permissionError("OPENAI_" + status, "Authentication or permission error");
        }
        if (status == 400 || status == 422) {
            return LlmError.validationError("OPENAI_" + status, "Invalid request payload");
        }
        return LlmError.transientError("OPENAI_" + status, "Upstream provider unavailable");
    }
}
