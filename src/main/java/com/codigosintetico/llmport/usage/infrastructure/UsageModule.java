package com.codigosintetico.llmport.usage.infrastructure;

import com.codigosintetico.llmport.llm.application.LlmGateway;
import com.codigosintetico.llmport.usage.application.BudgetedLlm;
import com.codigosintetico.llmport.usage.application.SpendingService;
import com.codigosintetico.llmport.usage.application.UsageJournal;
import com.codigosintetico.llmport.usage.domain.Budget;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class UsageModule {

    @Bean
    SpendingService spendingService(SpringDataUsageRepository repository, UsageProperties properties, Clock clock) {
        Budget budget = new Budget(properties.monthlyBudgetUsd());
        return new SpendingService(new JpaUsageRepository(repository), budget, properties.prices(), clock);
    }

    @Bean
    UsageJournal usageJournal() {
        return new Slf4jUsageJournal();
    }

    @Bean
    BudgetedLlm budgetedLlm(SpendingService spending, LlmGateway llm) {
        return new BudgetedLlm(spending, llm, usageJournal());
    }
}
