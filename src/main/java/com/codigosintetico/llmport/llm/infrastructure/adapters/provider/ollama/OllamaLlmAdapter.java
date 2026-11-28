package com.codigosintetico.llmport.llm.infrastructure.adapters.provider.ollama;

import com.codigosintetico.llmport.llm.application.dto.LlmError;
import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.application.dto.LlmRequest;
import com.codigosintetico.llmport.llm.application.ports.out.LlmPort;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.domain.model.StopReason;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

public final class OllamaLlmAdapter implements LlmPort {

    private final RestClient client;
    private final Map<TaskTier, String> models;

    public OllamaLlmAdapter(RestClient.Builder http, String baseUrl, Map<TaskTier, String> models) {
        this.client = http.baseUrl(baseUrl).build();
        this.models = Map.copyOf(models);
    }

    @Override
    public LlmExecutionResult execute(LlmRequest request) {
        try {
            JsonNode body = postChat(request);
            return mapSuccess(body);
        } catch (RestClientResponseException ex) {
            return new LlmExecutionResult.Failure(mapHttpError(ex.getStatusCode().value()));
        } catch (RestClientException ex) {
            return new LlmExecutionResult.Failure(LlmError.transientError("OLLAMA_IO", ex.getMessage()));
        }
    }

    private JsonNode postChat(LlmRequest request) {
        String model = models.getOrDefault(request.tier(), "llama3.2");
        List<Map<String, String>> messages = List.of(
                Map.of("role", "system", "content", request.systemPrompt()),
                Map.of("role", "user", "content", request.formattedUserContext()));
        Map<String, Object> payload = Map.of("model", model, "messages", messages, "stream", false);
        return client.post().uri("/api/chat").body(payload).retrieve().body(JsonNode.class);
    }

    private static LlmExecutionResult.Success mapSuccess(JsonNode body) {
        String content = body.path("message").path("content").asString("");
        StopReason stopReason = "length".equals(body.path("done_reason").asString())
                ? StopReason.MAX_TOKENS
                : StopReason.END_TURN;
        TokenUsage tokens = new TokenUsage(
                body.path("prompt_eval_count").asInt(0),
                body.path("eval_count").asInt(0));
        return new LlmExecutionResult.Success(content, stopReason, List.of(), tokens);
    }

    private static LlmError mapHttpError(int status) {
        if (status == 400 || status == 404) {
            return LlmError.validationError("OLLAMA_" + status, "Invalid model or request");
        }
        return LlmError.transientError("OLLAMA_" + status, "Local Ollama server error");
    }
}
