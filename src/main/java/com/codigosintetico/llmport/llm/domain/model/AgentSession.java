package com.codigosintetico.llmport.llm.domain.model;

import com.codigosintetico.llmport.llm.domain.exception.AgentDomainException;
import java.util.List;

public record AgentSession(
        String sessionId,
        CaseFacts caseFacts,
        Scratchpad scratchpad,
        int turnCount,
        int maxTurns,
        StopReason lastStopReason,
        List<ToolCall> pendingToolCalls) {

    public AgentSession {
        requireNonBlank(sessionId, "AgentSession sessionId must not be blank");
        requireCondition(caseFacts != null, "AgentSession caseFacts must not be null");
        requireCondition(maxTurns > 0, "AgentSession maxTurns must be positive");
        scratchpad = scratchpad == null ? Scratchpad.empty() : scratchpad;
        pendingToolCalls = pendingToolCalls == null ? List.of() : List.copyOf(pendingToolCalls);
    }

    private static void requireCondition(boolean valid, String message) {
        if (!valid) {
            throw new AgentDomainException(message);
        }
    }

    private static void requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new AgentDomainException(message);
        }
    }

    public static AgentSession start(String sessionId, CaseFacts caseFacts, int maxTurns) {
        return new AgentSession(sessionId, caseFacts, Scratchpad.empty(), 0, maxTurns, null, List.of());
    }

    public boolean canContinue() {
        boolean firstTurn = turnCount == 0;
        boolean toolRequested = lastStopReason == StopReason.TOOL_USE;
        return turnCount < maxTurns && (firstTurn || toolRequested);
    }

    public AgentSession recordTurn(StopReason stopReason, List<ToolCall> toolCalls, Scratchpad updatedPad) {
        if (turnCount >= maxTurns) {
            throw new AgentDomainException("AgentSession exceeded maxTurns: " + maxTurns);
        }
        return new AgentSession(
                sessionId, caseFacts, updatedPad, turnCount + 1, maxTurns, stopReason, toolCalls);
    }
}
