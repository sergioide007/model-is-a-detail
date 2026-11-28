package com.codigosintetico.llmport.llm.infrastructure.adapters.provider.fake;

import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.application.dto.LlmRequest;
import com.codigosintetico.llmport.llm.application.ports.out.LlmPort;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.domain.model.StopReason;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

public final class FakeLlmAdapter implements LlmPort {

    private final Queue<LlmExecutionResult> scriptedResponses;
    private final LlmExecutionResult fallbackResponse;

    public FakeLlmAdapter(List<LlmExecutionResult> scriptedResponses) {
        this.scriptedResponses = new ArrayDeque<>(scriptedResponses);
        this.fallbackResponse = new LlmExecutionResult.Success(
                "fake-ok", StopReason.END_TURN, List.of(), new TokenUsage(10, 5));
    }

    public FakeLlmAdapter() {
        this(List.of());
    }

    @Override
    public LlmExecutionResult execute(LlmRequest request) {
        LlmExecutionResult next = scriptedResponses.poll();
        return next != null ? next : fallbackResponse;
    }
}
