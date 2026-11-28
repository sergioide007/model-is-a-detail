package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.domain.AgentReport;
import com.codigosintetico.llmport.screening.domain.Evidence;
import com.codigosintetico.llmport.screening.domain.MalformedAssessment;
import com.codigosintetico.llmport.screening.domain.ModelAssessment;
import com.codigosintetico.llmport.screening.domain.ModelVerdict;
import com.codigosintetico.llmport.screening.domain.ScreeningRequest;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The same shape as ScreeningAgent (ask, parse, fall back to Unassessed) without the prompt, RAG or Jackson. */
final class SimulatedAgent implements Assessor {

    private static final Pattern VERDICT = Pattern.compile("\"verdict\"\\s*:\\s*\"(CLEAR|SUSPICIOUS)\"");
    private static final Pattern RATIONALE = Pattern.compile("\"rationale\"\\s*:\\s*\"([^\"]*)\"");

    private final RecordingProvider provider;

    SimulatedAgent(RecordingProvider provider) {
        this.provider = provider;
    }

    @Override
    public AgentReport assess(ScreeningRequest request, TaskTier tier) {
        Evidence evidence = askTheModel(new ChatRequest("simulated", request.situation(), tier));
        return new AgentReport(evidence, List.of("POL-03"), "transfer-screening@1.0.0");
    }

    private Evidence askTheModel(ChatRequest question) {
        try {
            Completion completion = provider.complete(question);
            return new Evidence.Assessed(parse(completion.text()), completion.provider());
        } catch (LlmUnavailable | MalformedAssessment failure) {
            return new Evidence.Unassessed(failure.getMessage());
        }
    }

    private static ModelAssessment parse(String text) {
        Matcher verdict = VERDICT.matcher(text);
        if (!verdict.find()) {
            throw new MalformedAssessment("the answer breaks the output contract");
        }
        Matcher why = RATIONALE.matcher(text);
        return new ModelAssessment(ModelVerdict.valueOf(verdict.group(1)), why.find() ? why.group(1) : "");
    }
}
