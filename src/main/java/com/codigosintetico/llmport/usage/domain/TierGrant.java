package com.codigosintetico.llmport.usage.domain;

import com.codigosintetico.llmport.llm.domain.TaskTier;

public sealed interface TierGrant {

    record Granted(TaskTier tier) implements TierGrant {
    }

    record Downgraded(TaskTier tier, String why) implements TierGrant {
    }

    record Denied(String why) implements TierGrant {
    }
}
