package com.codigosintetico.llmport.usage.domain;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import java.math.BigDecimal;

public record Budget(BigDecimal monthlyLimitUsd) {

    private static final BigDecimal DOWNGRADE_FROM = new BigDecimal("0.80");

    public TierGrant authorize(BigDecimal spentUsd, TaskTier requested) {
        if (reached(spentUsd, monthlyLimitUsd)) {
            return new TierGrant.Denied("the monthly LLM budget is spent");
        }
        if (requested != TaskTier.FAST && reached(spentUsd, monthlyLimitUsd.multiply(DOWNGRADE_FROM))) {
            return new TierGrant.Downgraded(TaskTier.FAST, "80% of the monthly LLM budget is spent");
        }
        return new TierGrant.Granted(requested);
    }

    private static boolean reached(BigDecimal spent, BigDecimal line) {
        return spent.compareTo(line) >= 0;
    }
}
