package com.codigosintetico.llmport.llm.application.dto;

import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.domain.model.StopReason;
import com.codigosintetico.llmport.llm.domain.model.ToolCall;
import java.util.List;

public sealed interface LlmExecutionResult permits LlmExecutionResult.Success, LlmExecutionResult.Failure {

    record Success(
            String content,
            StopReason stopReason,
            List<ToolCall> toolCalls,
            TokenUsage tokens) implements LlmExecutionResult {

        public Success {
            toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        }
    }

    record Failure(LlmError error) implements LlmExecutionResult {
    }
}
