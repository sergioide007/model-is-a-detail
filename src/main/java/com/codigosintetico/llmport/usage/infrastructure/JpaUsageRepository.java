package com.codigosintetico.llmport.usage.infrastructure;

import com.codigosintetico.llmport.usage.domain.LlmCall;
import com.codigosintetico.llmport.usage.domain.UsageRepository;
import java.math.BigDecimal;
import java.time.Instant;

final class JpaUsageRepository implements UsageRepository {

    private final SpringDataUsageRepository calls;

    JpaUsageRepository(SpringDataUsageRepository calls) {
        this.calls = calls;
    }

    @Override
    public void add(LlmCall call) {
        calls.save(LlmCallEntity.from(call));
    }

    @Override
    public BigDecimal spentSince(Instant from) {
        return calls.spentSince(from);
    }

    @Override
    public int callsSince(Instant from) {
        return calls.callsSince(from);
    }
}
