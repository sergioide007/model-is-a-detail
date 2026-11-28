package com.codigosintetico.llmport.runtime.infrastructure;

import com.codigosintetico.llmport.runtime.domain.MemoryGauge;
import com.codigosintetico.llmport.runtime.domain.RuntimeSnapshot;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Memory in megabytes; null when not known, such as container figures outside a container")
record MemoryReport(Instant at, int processors, long machineMb, Area heap, Area nonHeap, Area container,
        int platformThreads, long gcCollections, long gcAccumulatedMs) {

    static MemoryReport of(RuntimeSnapshot snapshot) {
        return new MemoryReport(snapshot.at(), snapshot.machine().processors(), snapshot.machine().memoryMb(),
                Area.of(snapshot.heap()), Area.of(snapshot.nonHeap()), Area.of(snapshot.container()),
                snapshot.platformThreads(), snapshot.gc().collections(), snapshot.gc().accumulatedMillis());
    }

    record Area(Long usedMb, Long committedMb, Long maxMb, Integer percentOfMax) {

        static Area of(MemoryGauge gauge) {
            return new Area(known(gauge.usedMb()), known(gauge.committedMb()), known(gauge.maxMb()),
                    gauge.bounded() ? gauge.percentOfMax() : null);
        }

        private static Long known(long megabytes) {
            return megabytes < 0 ? null : megabytes;
        }
    }
}
