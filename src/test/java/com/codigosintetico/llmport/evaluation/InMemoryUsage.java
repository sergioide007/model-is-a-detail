package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.usage.domain.LlmCall;
import com.codigosintetico.llmport.usage.domain.UsageRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** The evaluation spends no one's budget: the ledger lives and dies with the run. */
final class InMemoryUsage implements UsageRepository {

    private final List<LlmCall> calls = new ArrayList<>();

    @Override
    public void add(LlmCall call) {
        calls.add(call);
    }

    @Override
    public BigDecimal spentSince(Instant from) {
        return calls.stream().map(LlmCall::costUsd).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public int callsSince(Instant from) {
        return calls.size();
    }
}
