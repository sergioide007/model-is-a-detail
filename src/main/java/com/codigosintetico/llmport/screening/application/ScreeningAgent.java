package com.codigosintetico.llmport.screening.application;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import com.codigosintetico.llmport.prompt.application.PromptService;
import com.codigosintetico.llmport.prompt.domain.RenderedPrompt;
import com.codigosintetico.llmport.screening.domain.AgentReport;
import com.codigosintetico.llmport.screening.domain.AssessmentParser;
import com.codigosintetico.llmport.screening.domain.Evidence;
import com.codigosintetico.llmport.screening.domain.MalformedAssessment;
import com.codigosintetico.llmport.screening.domain.ScreeningRequest;
import com.codigosintetico.llmport.usage.application.BudgetedLlm;
import com.codigosintetico.llmport.usage.domain.BudgetExhausted;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class ScreeningAgent {

    private static final String PROMPT_ID = "transfer-screening";

    private final PolicyService policies;
    private final PromptService prompts;
    private final BudgetedLlm llm;
    private final AssessmentParser parser;

    public ScreeningAgent(PolicyService policies, PromptService prompts, BudgetedLlm llm, AssessmentParser parser) {
        this.policies = policies;
        this.prompts = prompts;
        this.llm = llm;
        this.parser = parser;
    }

    public AgentReport assess(ScreeningRequest request, TaskTier tier) {
        List<PolicyClause> clauses = policies.relevantTo(request.situation());
        RenderedPrompt prompt = prompts.render(PROMPT_ID, variablesFor(request, clauses));
        Evidence evidence = askTheModel(new ChatRequest(prompt.system(), prompt.user(), tier));
        return new AgentReport(evidence, clauses.stream().map(PolicyClause::id).toList(), prompt.reference());
    }

    private Evidence askTheModel(ChatRequest question) {
        try {
            Completion completion = llm.complete(question);
            return new Evidence.Assessed(parser.parse(completion.text()), completion.provider());
        } catch (LlmUnavailable | BudgetExhausted | MalformedAssessment failure) {
            return new Evidence.Unassessed(failure.getMessage());
        }
    }

    private static Map<String, String> variablesFor(ScreeningRequest request, List<PolicyClause> clauses) {
        String policy = clauses.stream()
                .map(clause -> "[" + clause.id() + "] " + clause.text())
                .collect(Collectors.joining("\n"));
        return Map.of("situation", request.situation(), "policy", policy);
    }
}
