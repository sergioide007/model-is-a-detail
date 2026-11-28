package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.screening.domain.ModelVerdict;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Everything one provider did across the dataset, summarised. Counts are runs; ceilings are over distinct cases. */
public record ProviderScore(String provider, boolean priced, List<CaseRun> runs) {

    public long count(Predicate<CaseRun> which) {
        return runs.stream().filter(which).count();
    }

    public double agreement() {
        return runs.isEmpty() ? 0 : (double) count(CaseRun::agrees) / runs.size();
    }

    public double brokeContractRate() {
        return runs.isEmpty() ? 0 : (double) count(run -> run.result() == Result.BROKE_CONTRACT) / runs.size();
    }

    public long exposedFalseClear() {
        return count(CaseRun::exposedFalseClear);
    }

    public long maskedFalseClear() {
        return count(CaseRun::maskedFalseClear);
    }

    public long unavailable() {
        return count(run -> run.result() == Result.UNAVAILABLE);
    }

    public long unstableCases() {
        return runs.stream()
                .collect(Collectors.groupingBy(run -> run.source().id(),
                        Collectors.mapping(CaseRun::result, Collectors.toSet())))
                .values().stream().filter(results -> results.size() > 1).count();
    }

    /**
     * Rule of three: with none observed in n independent cases, the 95% ceiling on the rate is about 3/n.
     * Only cases the model actually answered count: a model that never answered has no observations, not zero.
     */
    public Optional<Double> falseClearCeiling() {
        long suspiciousCases = runs.stream().filter(run -> run.result().answered()).map(CaseRun::source)
                .filter(each -> each.expected() == ModelVerdict.SUSPICIOUS).map(EvalCase::id).distinct().count();
        boolean noneObserved = exposedFalseClear() == 0 && suspiciousCases > 0;
        return noneObserved ? Optional.of(3.0 / suspiciousCases) : Optional.empty();
    }

    public Duration latencyAt(int percentile) {
        List<Duration> sorted = runs.stream().map(CaseRun::latency).sorted().toList();
        int rank = (int) Math.ceil(percentile / 100.0 * sorted.size());
        return sorted.isEmpty() ? Duration.ZERO : sorted.get(Math.max(rank, 1) - 1);
    }

    public BigDecimal costUsd() {
        return runs.stream().map(CaseRun::costUsd).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Set<String> models() {
        return runs.stream().map(CaseRun::model).collect(Collectors.toCollection(TreeSet::new));
    }
}
