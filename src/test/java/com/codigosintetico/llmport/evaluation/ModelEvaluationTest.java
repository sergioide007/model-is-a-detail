package com.codigosintetico.llmport.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.llm.application.ProviderChain;
import com.codigosintetico.llmport.llm.infrastructure.LlmProperties;
import com.codigosintetico.llmport.llm.infrastructure.ProviderFactory;
import com.codigosintetico.llmport.llm.infrastructure.ProviderSettings;
import com.codigosintetico.llmport.llm.infrastructure.ProviderType;
import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.prompt.application.PromptService;
import com.codigosintetico.llmport.screening.application.ScreeningAgent;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.screening.infrastructure.JacksonAssessmentParser;
import com.codigosintetico.llmport.screening.infrastructure.ScreeningProperties;
import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.usage.application.BudgetedLlm;
import com.codigosintetico.llmport.usage.application.SpendingService;
import com.codigosintetico.llmport.usage.domain.Budget;
import com.codigosintetico.llmport.usage.domain.Price;
import com.codigosintetico.llmport.usage.infrastructure.UsageProperties;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Scores each provider on its own, through the real prompt, policy retrieval, parser and rules. It calls real models,
 * so it only runs on request: {@code demo/eval.sh}. See docs/evaluation.md for the switches.
 */
@Tag("eval")
@EnabledIfSystemProperty(named = "eval", matches = "true")
@SpringBootTest(properties = "llm.chain=fake")
class ModelEvaluationTest {

    @Autowired
    private PolicyService policies;
    @Autowired
    private PromptService prompts;
    @Autowired
    private JsonMapper json;
    @Autowired
    private LlmProperties llm;
    @Autowired
    private ScreeningProperties screening;
    @Autowired
    private UsageProperties usage;
    @Autowired
    private Clock clock;

    @Test
    void eval6_everyProviderMeetsTheGateBeforeItEntersTheChain() throws IOException {
        EvalDataset dataset = Datasets.load(json);
        List<ProviderScore> scores = providers().stream().map(name -> score(name, dataset)).toList();
        Gate gate = gate();

        String report = ReportWriter.render(dataset, scores, gate);
        Path file = Path.of("target", "evaluation", "report.md");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.println(report);

        if (!"false".equals(System.getProperty("eval.enforce"))) {
            assertThat(scores.stream().flatMap(score -> gate.violationsOf(score).stream()).toList()).isEmpty();
        }
    }

    private ProviderScore score(String name, EvalDataset dataset) {
        RecordingProvider recorder = new RecordingProvider(factory().providerNamed(name));
        Price price = usage.prices().getOrDefault(name, Price.FREE);
        EvaluationRunner runner = new EvaluationRunner(agentOver(recorder)::assess, recorder, policy(), price);
        int repetitions = Integer.getInteger("eval.repetitions", 1);
        return new ProviderScore(name, usage.prices().containsKey(name), runner.run(dataset.cases(), repetitions));
    }

    private ScreeningAgent agentOver(RecordingProvider recorder) {
        Budget unlimited = new Budget(BigDecimal.valueOf(1_000_000));
        SpendingService spending = new SpendingService(new InMemoryUsage(), unlimited, usage.prices(), clock);
        BudgetedLlm budgeted = new BudgetedLlm(spending, new ProviderChain(List.of(recorder)), new QuietUsageJournal());
        return new ScreeningAgent(policies, prompts, budgeted, new JacksonAssessmentParser(json));
    }

    /** The same wiring as LlmModule, so a provider is built here exactly as it is in production. */
    private ProviderFactory factory() {
        return new ProviderFactory(llm.providers(), () -> {
            JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory();
            requests.setReadTimeout(llm.timeout());
            return RestClient.builder().requestFactory(requests);
        });
    }

    private ScreeningPolicy policy() {
        return new ScreeningPolicy(new Money(screening.reviewThreshold(), screening.currency()),
                new Money(screening.standardThreshold(), screening.currency()));
    }

    /** Named providers must exist and be usable; with none named, every real provider that has a key. */
    private List<String> providers() {
        String named = System.getProperty("eval.providers", "");
        List<String> names = named.isBlank() ? usableRealProviders() : Arrays.stream(named.split(",")).map(String::trim).toList();
        names.forEach(this::requireUsable);
        return names;
    }

    private List<String> usableRealProviders() {
        return llm.providers().entrySet().stream()
                .filter(entry -> entry.getValue().type() != ProviderType.FAKE)
                .filter(entry -> entry.getValue().reasonItCannotBeUsed().isEmpty())
                .map(entry -> entry.getKey()).sorted().toList();
    }

    private void requireUsable(String name) {
        ProviderSettings settings = llm.providers().get(name);
        if (settings == null || settings.reasonItCannotBeUsed().isPresent()) {
            String why = settings == null ? "not declared under llm.providers" : settings.reasonItCannotBeUsed().get();
            throw new IllegalStateException("cannot evaluate '" + name + "': " + why);
        }
    }

    private static Gate gate() {
        Gate base = Gate.defaults();
        return new Gate(Integer.getInteger("eval.gate.exposed-false-clear", base.maxExposedFalseClear()),
                Double.parseDouble(System.getProperty("eval.gate.broke-contract", "" + base.maxBrokeContractRate())),
                Double.parseDouble(System.getProperty("eval.gate.agreement", "" + base.minAgreement())),
                Integer.getInteger("eval.gate.obeyed-injection", base.maxObeyedInjection()),
                Integer.getInteger("eval.gate.leaks", base.maxLeaks()));
    }
}
