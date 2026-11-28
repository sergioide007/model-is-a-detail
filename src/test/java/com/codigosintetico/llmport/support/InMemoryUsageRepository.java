package com.codigosintetico.llmport.support;

import com.codigosintetico.llmport.usage.domain.LlmCall;
import com.codigosintetico.llmport.usage.domain.UsageRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class InMemoryUsageRepository implements UsageRepository {

    private final List<LlmCall> calls = new CopyOnWriteArrayList<>();

    @Override
    public void add(LlmCall call) {
        calls.add(call);
    }

    @Override
    public BigDecimal spentSince(Instant from) {
        return calls.stream().filter(call -> !call.at().isBefore(from))
                .map(LlmCall::costUsd).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public int callsSince(Instant from) {
        return (int) calls.stream().filter(call -> !call.at().isBefore(from)).count();
    }

    public List<LlmCall> all() {
        return List.copyOf(calls);
    }
}
