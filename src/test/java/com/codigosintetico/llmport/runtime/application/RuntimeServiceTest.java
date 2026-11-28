package com.codigosintetico.llmport.runtime.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.runtime.domain.GarbageCollection;
import com.codigosintetico.llmport.runtime.domain.Machine;
import com.codigosintetico.llmport.runtime.domain.MemoryGauge;
import com.codigosintetico.llmport.runtime.domain.RuntimeSnapshot;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuntimeServiceTest {

    private static final long MB = 1024L * 1024L;
    private static final double THRESHOLD = 0.9;

    private final List<String> journaled = new ArrayList<>();

    @Test
    void run3_aHeapNearItsMaximumIsWarned() {
        service(gauge(950, 1000), MemoryGauge.unknown()).warnIfUnderPressure();

        assertThat(journaled).containsExactly("under pressure at 0.9");
    }

    @Test
    void run3_aContainerNearItsLimitIsWarnedEvenWhenTheHeapIsCalm() {
        service(gauge(100, 1000), gauge(700, 768)).warnIfUnderPressure();

        assertThat(journaled).containsExactly("under pressure at 0.9");
    }

    @Test
    void run3_calmMemoryWritesNothing() {
        service(gauge(100, 1000), gauge(300, 768)).warnIfUnderPressure();

        assertThat(journaled).isEmpty();
    }

    @Test
    void run2_theStartIsAnnouncedWithWhatTheJvmDetected() {
        service(gauge(100, 1000), MemoryGauge.unknown()).announceStart();

        assertThat(journaled).containsExactly("started with 4 processors");
    }

    private RuntimeService service(MemoryGauge heap, MemoryGauge container) {
        RuntimeSnapshot snapshot = new RuntimeSnapshot(Instant.EPOCH, new Machine(4, 8192 * MB), heap,
                gauge(50, -1), container, 20, new GarbageCollection(3, 12));
        return new RuntimeService(() -> snapshot, new ListJournal(), THRESHOLD);
    }

    private static MemoryGauge gauge(long usedMb, long maxMb) {
        return new MemoryGauge(usedMb * MB, usedMb * MB, maxMb < 0 ? MemoryGauge.UNKNOWN : maxMb * MB);
    }

    private final class ListJournal implements RuntimeJournal {

        @Override
        public void started(RuntimeSnapshot snapshot) {
            journaled.add("started with " + snapshot.machine().processors() + " processors");
        }

        @Override
        public void underPressure(RuntimeSnapshot snapshot, double threshold) {
            journaled.add("under pressure at " + threshold);
        }
    }
}
