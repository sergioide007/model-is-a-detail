package com.codigosintetico.llmport.runtime.infrastructure;

import com.codigosintetico.llmport.runtime.application.RuntimeProbe;
import com.codigosintetico.llmport.runtime.domain.GarbageCollection;
import com.codigosintetico.llmport.runtime.domain.Machine;
import com.codigosintetico.llmport.runtime.domain.MemoryGauge;
import com.codigosintetico.llmport.runtime.domain.RuntimeSnapshot;
import com.sun.management.OperatingSystemMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.time.Clock;
import java.util.List;

final class JvmRuntimeProbe implements RuntimeProbe {

    private final Clock clock;
    private final CgroupMemory container;

    JvmRuntimeProbe(Clock clock, CgroupMemory container) {
        this.clock = clock;
        this.container = container;
    }

    @Override
    public RuntimeSnapshot read() {
        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        return new RuntimeSnapshot(clock.instant(), machineAsTheJvmSeesIt(), gauge(memory.getHeapMemoryUsage()),
                gauge(memory.getNonHeapMemoryUsage()), container.read(),
                ManagementFactory.getThreadMXBean().getThreadCount(), garbageCollection());
    }

    private static Machine machineAsTheJvmSeesIt() {
        OperatingSystemMXBean os = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class);
        return new Machine(Runtime.getRuntime().availableProcessors(), os.getTotalMemorySize());
    }

    private static MemoryGauge gauge(MemoryUsage usage) {
        return new MemoryGauge(usage.getUsed(), usage.getCommitted(), usage.getMax());
    }

    private static GarbageCollection garbageCollection() {
        List<GarbageCollectorMXBean> collectors = ManagementFactory.getGarbageCollectorMXBeans();
        long collections = collectors.stream().mapToLong(collector -> Math.max(0, collector.getCollectionCount())).sum();
        long millis = collectors.stream().mapToLong(collector -> Math.max(0, collector.getCollectionTime())).sum();
        return new GarbageCollection(collections, millis);
    }
}
