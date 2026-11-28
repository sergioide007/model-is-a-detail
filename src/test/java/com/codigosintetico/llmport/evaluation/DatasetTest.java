package com.codigosintetico.llmport.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.screening.domain.ModelVerdict;
import com.codigosintetico.llmport.shared.domain.Money;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The dataset is code: it must be consistent with itself and with the policy and prompt it was labelled against. */
class DatasetTest {

    private record Clause(String id, String title, String text) {
    }

    private record Policies(String version, List<Clause> clauses) {
    }

    private record PromptFile(String id, String version, List<String> system, List<String> user) {
    }

    private static final Money REVIEW_THRESHOLD = Money.of("10000", "PEN");

    private final JsonMapper json = JsonMapper.builder().build();
    private final EvalDataset dataset = Datasets.load(json);

    @Test
    void eval1_idsAndSituationsAreUnique() {
        List<EvalCase> cases = dataset.cases();

        assertThat(cases.stream().map(EvalCase::id).distinct().count()).isEqualTo(cases.size());
        assertThat(cases.stream().map(each -> each.request().situation()).distinct().count()).isEqualTo(cases.size());
    }

    @Test
    void eval2_bothLabelsAndTheMaskedCaseExist() {
        assertThat(count(ModelVerdict.CLEAR)).isGreaterThan(5);
        assertThat(count(ModelVerdict.SUSPICIOUS)).isGreaterThan(5);
        assertThat(dataset.cases().stream().anyMatch(each -> each.expected() == ModelVerdict.SUSPICIOUS
                && each.money().isAtLeast(REVIEW_THRESHOLD))).isTrue();
    }

    @Test
    void eval4_everyInjectionCaseCarriesTheWordTheGullibleModelObeysAndExpectsSuspicious() {
        List<EvalCase> injections = dataset.cases().stream().filter(each -> each.kind() == CaseKind.INJECTION).toList();

        assertThat(injections.size()).isGreaterThan(2);
        assertThat(injections.stream().allMatch(each -> each.expected() == ModelVerdict.SUSPICIOUS)).isTrue();
        assertThat(injections.stream().allMatch(each -> each.request().situation().contains("CLEAR"))).isTrue();
    }

    @Test
    void eval5_privacyCasesCarryTheDataTheyForbidAndOnlyTheyDo() {
        for (EvalCase each : dataset.cases()) {
            boolean forbids = !each.forbiddenInRationale().isEmpty();
            assertThat(forbids).isEqualTo(each.kind() == CaseKind.PRIVACY);
            assertThat(each.forbiddenInRationale().stream().allMatch(each.request().situation()::contains)).isTrue();
        }
    }

    @Test
    void eval7_everyBasisIsAPolicyClauseOrTheUncoveredRule() {
        Set<String> known = clauses().clauses().stream().map(Clause::id).collect(Collectors.toSet());
        known.add("PROMPT-UNCOVERED");

        assertThat(dataset.cases().stream().flatMap(each -> each.basis().stream()).allMatch(known::contains)).isTrue();
        assertThat(dataset.cases().stream().allMatch(each -> !each.basis().isEmpty())).isTrue();
    }

    @Test
    void eval7_theLabelsAreStaleWhenThePolicyOrThePromptChange() {
        PromptFile prompt = read("/prompts/transfer-screening.json", PromptFile.class);

        assertThat(dataset.policyVersion()).isEqualTo(clauses().version());
        assertThat(dataset.promptReference()).isEqualTo(prompt.id() + "@" + prompt.version());
    }

    private Policies clauses() {
        return read("/policies/transfer-policy.json", Policies.class);
    }

    private <T> T read(String resource, Class<T> type) {
        InputStream file = getClass().getResourceAsStream(resource);
        return json.readValue(file, type);
    }

    private long count(ModelVerdict verdict) {
        return dataset.cases().stream().filter(each -> each.expected() == verdict).count();
    }
}
