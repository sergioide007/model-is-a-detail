package com.codigosintetico.llmport.runtime.domain;

import java.time.Instant;

public record RuntimeSnapshot(Instant at, Machine machine, MemoryGauge heap, MemoryGauge nonHeap,
        MemoryGauge container, int platformThreads, GarbageCollection gc) {

    public boolean underPressure(double fraction) {
        return heap.fullerThan(fraction) || container.fullerThan(fraction);
    }

    public boolean insideAContainer() {
        return container.measured();
    }
}
