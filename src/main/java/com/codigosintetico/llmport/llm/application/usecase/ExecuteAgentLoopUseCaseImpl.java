package com.codigosintetico.llmport.llm.application.usecase;

import com.codigosintetico.llmport.llm.application.dto.LlmError;
import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.application.dto.LlmRequest;
import com.codigosintetico.llmport.llm.application.ports.in.ExecuteAgentLoopUseCase;
import com.codigosintetico.llmport.llm.application.ports.out.CaseFactsRepositoryPort;
import com.codigosintetico.llmport.llm.application.ports.out.LlmPort;
import com.codigosintetico.llmport.llm.application.ports.out.ToolExecutionPort;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.model.AgentSession;
import com.codigosintetico.llmport.llm.domain.model.CaseFacts;
import com.codigosintetico.llmport.llm.domain.model.Scratchpad;
import com.codigosintetico.llmport.llm.domain.model.StopReason;
import com.codigosintetico.llmport.llm.domain.model.ToolCall;

public final class ExecuteAgentLoopUseCaseImpl implements ExecuteAgentLoopUseCase {

    private static final String SYSTEM_PROMPT = "You are an autonomous agent. Use tools when needed.";

    private final LlmPort llmPort;
    private final ToolExecutionPort toolExecutionPort;
    private final CaseFactsRepositoryPort caseFactsRepository;
    private final int maxTurns;
    private final int maxRetries;

    public ExecuteAgentLoopUseCaseImpl(
            LlmPort llmPort,
            ToolExecutionPort toolExecutionPort,
            CaseFactsRepositoryPort caseFactsRepository) {
        this(llmPort, toolExecutionPort, caseFactsRepository, 6, 2);
    }

    public ExecuteAgentLoopUseCaseImpl(
            LlmPort llmPort,
            ToolExecutionPort toolExecutionPort,
            CaseFactsRepositoryPort caseFactsRepository,
            int maxTurns,
            int maxRetries) {
        this.llmPort = llmPort;
        this.toolExecutionPort = toolExecutionPort;
        this.caseFactsRepository = caseFactsRepository;
        this.maxTurns = maxTurns;
        this.maxRetries = maxRetries;
    }

    @Override
    public LlmExecutionResult execute(String sessionId, CaseFacts caseFacts, TaskTier tier, String userPrompt) {
        caseFactsRepository.save(caseFacts);
        AgentSession session = AgentSession.start(sessionId, caseFacts, maxTurns);
        return runLoop(session, tier, userPrompt);
    }

    private LlmExecutionResult runLoop(AgentSession session, TaskTier tier, String prompt) {
        while (session.canContinue()) {
            LlmExecutionResult result = executeWithRetry(buildRequest(session, tier, prompt));
            if (!(result instanceof LlmExecutionResult.Success step) || step.stopReason() != StopReason.TOOL_USE) {
                return result;
            }
            session = applyTools(session, step);
        }
        return new LlmExecutionResult.Failure(LlmError.businessError("MAX_TURNS_EXCEEDED", "Max turns: " + maxTurns));
    }

    private LlmRequest buildRequest(AgentSession session, TaskTier tier, String prompt) {
        return new LlmRequest(tier, SYSTEM_PROMPT, prompt, session.caseFacts(), session.scratchpad());
    }

    private LlmExecutionResult executeWithRetry(LlmRequest request) {
        LlmExecutionResult result = llmPort.execute(request);
        for (int attempt = 0; attempt < maxRetries && isRetryableFailure(result); attempt++) {
            result = llmPort.execute(request);
        }
        return result;
    }

    private static boolean isRetryableFailure(LlmExecutionResult result) {
        return result instanceof LlmExecutionResult.Failure failure && failure.error().isRetryable();
    }

    private AgentSession applyTools(AgentSession session, LlmExecutionResult.Success step) {
        Scratchpad updated = session.scratchpad();
        for (ToolCall call : step.toolCalls()) {
            String output = toolExecutionPort.executeTool(call);
            updated = updated.append(call.name() + " -> " + output);
        }
        return session.recordTurn(step.stopReason(), step.toolCalls(), updated);
    }
}
