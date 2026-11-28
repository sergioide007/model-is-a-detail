package com.codigosintetico.llmport.usage.application;

import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.usage.domain.Budget;
import com.codigosintetico.llmport.usage.domain.LlmCall;
import com.codigosintetico.llmport.usage.domain.Price;
import com.codigosintetico.llmport.usage.domain.TierGrant;
import com.codigosintetico.llmport.usage.domain.UsageRepository;
import com.codigosintetico.llmport.usage.domain.UsageSummary;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Map;

public final class SpendingService {

    private final UsageRepository calls;
    private final Budget budget;
    private final Map<String, Price> pricesByProvider;
    private final Clock clock;

    public SpendingService(UsageRepository calls, Budget budget, Map<String, Price> pricesByProvider, Clock clock) {
        this.calls = calls;
        this.budget = budget;
        this.pricesByProvider = Map.copyOf(pricesByProvider);
        this.clock = clock;
    }

    public TierGrant authorize(TaskTier requested) {
        return budget.authorize(calls.spentSince(startOfThisMonth()), requested);
    }

    public LlmCall record(Completion completion, TaskTier tier) {
        Price price = pricesByProvider.getOrDefault(completion.provider(), Price.FREE);
        LlmCall call = new LlmCall(completion, tier, price.costOf(completion.tokens()), clock.instant());
        calls.add(call);
        return call;
    }

    public UsageSummary summaryOfThisMonth() {
        Instant from = startOfThisMonth();
        return new UsageSummary(calls.spentSince(from), budget.monthlyLimitUsd(), calls.callsSince(from));
    }

    private Instant startOfThisMonth() {
        return YearMonth.now(clock).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
