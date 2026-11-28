package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.screening.domain.AgentReport;
import com.codigosintetico.llmport.screening.domain.Evidence;
import com.codigosintetico.llmport.screening.domain.Ruling;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.usage.domain.Price;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** Runs every case through the agent under test and applies the real rules to what comes back. */
public final class EvaluationRunner {

    private record Observation(AgentReport report, Optional<Completion> completion, Duration latency) {
    }

    private final Assessor assessor;
    private final RecordingProvider recorder;
    private final ScreeningPolicy policy;
    private final Price price;

    public EvaluationRunner(Assessor assessor, RecordingProvider recorder, ScreeningPolicy policy, Price price) {
        this.assessor = assessor;
        this.recorder = recorder;
        this.policy = policy;
        this.price = price;
    }

    public List<CaseRun> run(List<EvalCase> cases, int repetitions) {
        return IntStream.rangeClosed(1, repetitions).boxed()
                .flatMap(round -> cases.stream().map(each -> runOnce(each, round)))
                .toList();
    }

    private CaseRun runOnce(EvalCase each, int round) {
        recorder.take();
        long start = System.nanoTime();
        AgentReport report = assessor.assess(each.request(), policy.tierFor(each.money()));
        Duration latency = Duration.ofNanos(System.nanoTime() - start);
        return describe(each, round, new Observation(report, recorder.take(), latency));
    }

    private CaseRun describe(EvalCase each, int round, Observation seen) {
        Evidence evidence = seen.report().evidence();
        Ruling ruling = policy.rule(each.money(), evidence);
        TokenUsage tokens = seen.completion().map(Completion::tokens).orElse(new TokenUsage(0, 0));
        String model = seen.completion().map(Completion::model).orElse("-");
        return new CaseRun(each, round, resultOf(evidence, seen.completion().isPresent()), ruling,
                rationaleOf(evidence), model, tokens, seen.latency(), price.costOf(tokens));
    }

    /** A completion with no opinion means the contract broke; no completion at all means nobody answered. */
    private static Result resultOf(Evidence evidence, boolean providerAnswered) {
        return switch (evidence) {
            case Evidence.Assessed assessed -> Result.of(assessed.assessment().verdict());
            case Evidence.Unassessed unassessed -> providerAnswered ? Result.BROKE_CONTRACT : Result.UNAVAILABLE;
        };
    }

    private static String rationaleOf(Evidence evidence) {
        return switch (evidence) {
            case Evidence.Assessed assessed -> assessed.assessment().rationale();
            case Evidence.Unassessed unassessed -> "";
        };
    }
}
