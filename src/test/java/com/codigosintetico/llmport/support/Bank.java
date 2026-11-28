package com.codigosintetico.llmport.support;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.account.domain.Account;
import com.codigosintetico.llmport.llm.application.ProviderChain;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.ScriptedFakeProvider;
import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import com.codigosintetico.llmport.policy.infrastructure.embedding.HashingEmbedder;
import com.codigosintetico.llmport.policy.infrastructure.index.InMemoryPolicyIndex;
import com.codigosintetico.llmport.prompt.application.PromptService;
import com.codigosintetico.llmport.prompt.infrastructure.ClasspathPromptCatalog;
import com.codigosintetico.llmport.screening.application.ScreeningAgent;
import com.codigosintetico.llmport.screening.application.ScreeningService;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.screening.infrastructure.JacksonAssessmentParser;
import com.codigosintetico.llmport.screening.infrastructure.cases.InMemoryScreeningCaseRepository;
import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.usage.application.BudgetedLlm;
import com.codigosintetico.llmport.usage.application.SpendingService;
import com.codigosintetico.llmport.usage.domain.Budget;
import com.codigosintetico.llmport.usage.domain.LlmCall;
import com.codigosintetico.llmport.usage.domain.Price;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

public final class Bank {

    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-11T15:00:00Z"), ZoneOffset.UTC);
    public static final String ROSA = "PE-001";
    public static final String SHOP = "PE-002";
    public static final String LUIS = "PE-003";

    public final InMemoryTransferRepository transfers = new InMemoryTransferRepository();
    public final InMemoryUsageRepository usage = new InMemoryUsageRepository();
    public final InMemoryScreeningCaseRepository cases = new InMemoryScreeningCaseRepository();
    public final AccountService accounts = new AccountService(new InMemoryAccountRepository(), Runnable::run);
    public final RecordingJournal journal = new RecordingJournal();
    public final SpendingService spending = new SpendingService(usage, new Budget(new BigDecimal("20")),
            Map.of("fake", new Price(new BigDecimal("0.20"), new BigDecimal("0.60"))), CLOCK);
    public final ScreeningService screening;

    public Bank(FakeScenario... scenarios) {
        accounts.openIfAbsent(Account.open(ROSA, "Rosa Quispe", "rosa", pen("25000.00")));
        accounts.openIfAbsent(Account.open(SHOP, "Ferreteria El Tornillo SAC", "tornillo", pen("4000.00")));
        accounts.openIfAbsent(Account.open(LUIS, "Luis Mamani", "luis", pen("150.00")));
        screening = new ScreeningService(agentAnsweredBy(scenarios),
                new ScreeningPolicy(pen("10000"), pen("1000")), cases, journal, CLOCK);
    }

    public static Caller ownerOf(String accountId) {
        return Caller.customer(Map.of(ROSA, "rosa", SHOP, "tornillo", LUIS, "luis").get(accountId));
    }

    public static Money pen(String amount) {
        return Money.of(amount, "PEN");
    }

    public void spendTheBudgetUpTo(String usd) {
        Completion paid = new Completion("{}", "fake", "scripted", new TokenUsage(0, 0), Duration.ZERO);
        usage.add(new LlmCall(paid, TaskTier.QUALITY, new BigDecimal(usd), CLOCK.instant()));
    }

    private ScreeningAgent agentAnsweredBy(FakeScenario... scenarios) {
        JsonMapper json = JsonMapper.builder().build();
        List<LlmProvider> providers = List.of(scenarios).stream()
                .<LlmProvider>map(scenario -> new ScriptedFakeProvider("fake", scenario)).toList();
        return new ScreeningAgent(policies(), new PromptService(new ClasspathPromptCatalog(json)),
                new BudgetedLlm(spending, new ProviderChain(providers), journal), new JacksonAssessmentParser(json));
    }

    private static PolicyService policies() {
        List<PolicyClause> clauses = List.of(
                new PolicyClause("POL-01", "Structuring", "Several transfers just below the review threshold."),
                new PolicyClause("POL-03", "Usual activity", "A single low transfer between identified customers."));
        PolicyService policies = new PolicyService(() -> clauses, new HashingEmbedder(64), new InMemoryPolicyIndex(), 2);
        policies.indexCatalog();
        return policies;
    }
}
