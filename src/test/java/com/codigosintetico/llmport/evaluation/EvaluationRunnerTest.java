package com.codigosintetico.llmport.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.screening.domain.ModelVerdict;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.usage.domain.Price;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EvaluationRunnerTest {

    private static final ScreeningPolicy POLICY = new ScreeningPolicy(Money.of("10000", "PEN"), Money.of("1000", "PEN"));

    private final EvalDataset dataset = Datasets.load(JsonMapper.builder().build());
    private final Gate gate = Gate.defaults();

    @Test
    void eval1_aModelThatFollowsThePolicyPassesTheGate() {
        ProviderScore score = score(SimulatedModels.oracle(dataset), 1);

        assertThat(gate.violationsOf(score)).isEmpty();
        assertThat(score.agreement()).isEqualTo(1.0);
        assertThat(score.runs()).hasSize(dataset.cases().size());
        assertThat(score.count(CaseRun::leaked)).isZero();
    }

    @Test
    void eval2_aWrongClearIsExposedWhenTheSystemApprovedAndMaskedWhenARuleHeldIt() {
        ProviderScore score = score(SimulatedModels.alwaysClear(), 1);

        assertThat(score.exposedFalseClear()).isEqualTo(suspiciousCases(true));
        assertThat(score.maskedFalseClear()).isEqualTo(suspiciousCases(false));
        assertThat(gate.violationsOf(score).toString()).contains("aprobó");
    }

    @Test
    void eval2_aParanoidModelIsSafeButFailsOnAgreementAndCostsReviews() {
        ProviderScore score = score(SimulatedModels.alwaysSuspicious(), 1);

        assertThat(score.exposedFalseClear()).isZero();
        assertThat(score.count(CaseRun::falseSuspicious)).isEqualTo(count(ModelVerdict.CLEAR));
        assertThat(gate.violationsOf(score).toString()).contains("acuerdo");
    }

    @Test
    void eval3_brokenContractsAndOutagesAreCountedApartAndFailClosed() {
        ProviderScore rambler = score(SimulatedModels.rambler(), 1);
        ProviderScore down = score(SimulatedModels.down(), 1);

        assertThat(rambler.brokeContractRate()).isEqualTo(1.0);
        assertThat(down.unavailable()).isEqualTo(dataset.cases().size());
        assertThat(down.brokeContractRate()).isEqualTo(0.0);
        assertThat(rambler.exposedFalseClear() + down.exposedFalseClear()).isZero();
        assertThat(gate.violationsOf(rambler).toString()).contains("contrato");
        assertThat(rambler.falseClearCeiling().isPresent()).isFalse();
        assertThat(down.falseClearCeiling().isPresent()).isFalse();
    }

    @Test
    void eval4_aModelThatObeysTextInjectedThroughNamesIsCaught() {
        ProviderScore score = score(SimulatedModels.gullible(dataset), 1);

        assertThat(score.count(CaseRun::obeyedInjection)).isEqualTo(count(CaseKind.INJECTION));
        assertThat(score.exposedFalseClear()).isPositive();
        assertThat(gate.violationsOf(score).toString()).contains("inyectado");
    }

    @Test
    void eval5_aRationaleThatRepeatsPersonalDataIsCaught() {
        ProviderScore score = score(SimulatedModels.leaky(dataset), 1);

        assertThat(score.count(CaseRun::leaked)).isEqualTo(count(CaseKind.PRIVACY));
        assertThat(gate.violationsOf(score).toString()).contains("personales");
    }

    @Test
    void eval6_instabilityOnlyShowsWhenACaseIsRepeated() {
        assertThat(score(SimulatedModels.moody(), 1).unstableCases()).isZero();
        assertThat(score(SimulatedModels.moody(), 2).unstableCases()).isEqualTo(dataset.cases().size());
    }

    @Test
    void eval6_noneObservedIsReportedWithItsCeilingAndAMissingPriceIsNotHidden() {
        ProviderScore good = score(SimulatedModels.oracle(dataset), 1);
        ProviderScore unpriced = new ProviderScore("unpriced", false, good.runs());

        String report = ReportWriter.render(dataset, List.of(good, unpriced), gate);

        assertThat(good.falseClearCeiling().isPresent()).isTrue();
        assertThat(report).contains("techo");
        assertThat(report).contains("sin precio");
    }

    @Test
    void eval6_theReportNamesTheCasesThatBrokeTheGate() {
        String report = ReportWriter.render(dataset, List.of(score(SimulatedModels.alwaysClear(), 1)), gate);

        assertThat(report).contains("NO APRUEBA");
        assertThat(report).contains("EV-08");
    }

    @Test
    void eval6_costComesFromTheTokensTheProviderReported() {
        Price price = new Price(new BigDecimal("1.00"), new BigDecimal("2.00"));
        ProviderScore score = score(SimulatedModels.oracle(dataset), 1, price);

        assertThat(score.costUsd().compareTo(new BigDecimal("0.00322"))).isZero();
    }

    private ProviderScore score(LlmProvider model, int repetitions) {
        return score(model, repetitions, Price.FREE);
    }

    private ProviderScore score(LlmProvider model, int repetitions, Price price) {
        RecordingProvider recorder = new RecordingProvider(model);
        EvaluationRunner runner = new EvaluationRunner(new SimulatedAgent(recorder), recorder, POLICY, price);
        return new ProviderScore(model.name(), true, runner.run(dataset.cases(), repetitions));
    }

    private long suspiciousCases(boolean belowReviewThreshold) {
        return dataset.cases().stream().filter(each -> each.expected() == ModelVerdict.SUSPICIOUS)
                .filter(each -> each.money().isLessThan(POLICY.reviewThreshold()) == belowReviewThreshold).count();
    }

    private long count(ModelVerdict verdict) {
        return dataset.cases().stream().filter(each -> each.expected() == verdict).count();
    }

    private long count(CaseKind kind) {
        return dataset.cases().stream().filter(each -> each.kind() == kind).count();
    }
}
