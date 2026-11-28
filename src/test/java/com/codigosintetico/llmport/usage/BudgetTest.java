package com.codigosintetico.llmport.usage;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import com.codigosintetico.llmport.support.Bank;
import com.codigosintetico.llmport.usage.domain.Budget;
import com.codigosintetico.llmport.usage.domain.TierGrant;
import java.math.BigDecimal;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class BudgetTest {

    private final Budget budget = new Budget(new BigDecimal("20"));

    @Test
    void use2_belowEightyPercentTheRequestedTierIsGranted() {
        assertThat(budget.authorize(new BigDecimal("15.99"), TaskTier.QUALITY))
                .isEqualTo(new TierGrant.Granted(TaskTier.QUALITY));
    }

    @Test
    void use3_fromEightyPercentTheTierIsDowngradedToFast() {
        assertThat(budget.authorize(new BigDecimal("16.00"), TaskTier.QUALITY))
                .isInstanceOf(TierGrant.Downgraded.class);
    }

    @Test
    void use4_atTheLimitSpendingIsDenied() {
        assertThat(budget.authorize(new BigDecimal("20.00"), TaskTier.FAST)).isInstanceOf(TierGrant.Denied.class);
    }

    @Test
    void use1_everyAnsweredCallIsRecordedWithItsCost() {
        Bank bank = new Bank(FakeScenario.CLEAR);
        Completion answered = new Completion("{}", "fake", "m", new TokenUsage(1_000_000, 500_000), Duration.ZERO);

        bank.spending.record(answered, TaskTier.BALANCED);

        assertThat(bank.spending.summaryOfThisMonth().calls()).isEqualTo(1);
        assertThat(bank.spending.summaryOfThisMonth().spentUsd()).isEqualByComparingTo("0.50");
    }
}
