package com.codigosintetico.llmport.llm.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.llm.application.dto.LlmError;
import com.codigosintetico.llmport.llm.application.dto.LlmExecutionResult;
import com.codigosintetico.llmport.llm.application.ports.out.CaseFactsRepositoryPort;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.domain.model.CaseFacts;
import com.codigosintetico.llmport.llm.domain.model.StopReason;
import com.codigosintetico.llmport.llm.domain.model.ToolCall;
import com.codigosintetico.llmport.llm.infrastructure.adapters.mcp.McpToolExecutionAdapter;
import com.codigosintetico.llmport.llm.infrastructure.adapters.persistence.InMemoryCaseFactsAdapter;
import com.codigosintetico.llmport.llm.infrastructure.adapters.provider.fake.FakeLlmAdapter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExecuteAgentLoopUseCaseImplTest {

    @Test
    void executesMultiTurnToolLoopAndPreservesCaseFacts() {
        ToolCall call = new ToolCall("tc-1", "read_diff", Map.of("file", "AgentSession.java"));
        FakeLlmAdapter llm = new FakeLlmAdapter(List.of(
                new LlmExecutionResult.Success("need diff", StopReason.TOOL_USE, List.of(call), new TokenUsage(12, 8)),
                new LlmExecutionResult.Success("LGTM", StopReason.END_TURN, List.of(), new TokenUsage(20, 4))));
        McpToolExecutionAdapter mcp = new McpToolExecutionAdapter(Map.of("read_diff", args -> "+ record AgentSession"));
        CaseFactsRepositoryPort repo = new InMemoryCaseFactsAdapter();
        ExecuteAgentLoopUseCaseImpl useCase = new ExecuteAgentLoopUseCaseImpl(llm, mcp, repo);

        CaseFacts facts = new CaseFacts("case-101", Map.of("tenant", "acme"));
        LlmExecutionResult result = useCase.execute("sess-1", facts, TaskTier.BALANCED, "Check diff");

        assertThat(result).isInstanceOf(LlmExecutionResult.Success.class);
        assertThat(((LlmExecutionResult.Success) result).content()).isEqualTo("LGTM");
        assertThat(repo.findByCaseId("case-101")).contains(facts);
    }

    @Test
    void retriesTransientErrorsAndSucceeds() {
        List<String> observedContexts = new ArrayList<>();
        FakeLlmAdapter llm = new FakeLlmAdapter(List.of(
                new LlmExecutionResult.Failure(LlmError.transientError("429", "rate limited")),
                new LlmExecutionResult.Success("recovered", StopReason.END_TURN, List.of(), new TokenUsage(5, 3))));
        ExecuteAgentLoopUseCaseImpl useCase = new ExecuteAgentLoopUseCaseImpl(
                req -> {
                    observedContexts.add(req.formattedUserContext());
                    return llm.execute(req);
                },
                new McpToolExecutionAdapter(Map.of()),
                new InMemoryCaseFactsAdapter());

        LlmExecutionResult result = useCase.execute(
                "sess-2", new CaseFacts("case-202", Map.of("rule", "ARC-1")), TaskTier.FAST, "Run");

        assertThat(result).isInstanceOf(LlmExecutionResult.Success.class);
        assertThat(observedContexts).hasSize(2);
        assertThat(observedContexts.getFirst()).contains("[CASE_FACTS id=case-202]");
    }

    @Test
    void failsClosedOnNonRetryablePermissionError() {
        FakeLlmAdapter llm = new FakeLlmAdapter(List.of(
                new LlmExecutionResult.Failure(LlmError.permissionError("401", "invalid key"))));
        ExecuteAgentLoopUseCaseImpl useCase = new ExecuteAgentLoopUseCaseImpl(
                llm, new McpToolExecutionAdapter(Map.of()), new InMemoryCaseFactsAdapter());

        LlmExecutionResult result = useCase.execute(
                "sess-3", new CaseFacts("case-303", Map.of()), TaskTier.QUALITY, "Audit");

        assertThat(result).isInstanceOf(LlmExecutionResult.Failure.class);
        LlmError error = ((LlmExecutionResult.Failure) result).error();
        assertThat(error.category()).isEqualTo(LlmError.Category.PERMISSION);
        assertThat(error.isRetryable()).isFalse();
    }

    @Test
    void reviewCodeUseCaseDelegatesToAgentLoop() {
        FakeLlmAdapter llm = new FakeLlmAdapter(List.of(
                new LlmExecutionResult.Success("approved", StopReason.END_TURN, List.of(), new TokenUsage(8, 2))));
        ExecuteAgentLoopUseCaseImpl loop = new ExecuteAgentLoopUseCaseImpl(
                llm, new McpToolExecutionAdapter(Map.of()), new InMemoryCaseFactsAdapter());
        ReviewCodeUseCase reviewCode = new ReviewCodeUseCase(loop);

        LlmExecutionResult result = reviewCode.review("rev-1", "model-is-a-detail", "added StopReason");

        assertThat(result).isInstanceOf(LlmExecutionResult.Success.class);
        assertThat(((LlmExecutionResult.Success) result).content()).isEqualTo("approved");
    }
}
