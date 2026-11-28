package com.codigosintetico.llmport.usage.domain;

import java.math.BigDecimal;
import java.time.Instant;

public interface UsageRepository {

    void add(LlmCall call);

    BigDecimal spentSince(Instant from);

    int callsSince(Instant from);
}
