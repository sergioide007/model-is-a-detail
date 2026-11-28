package com.codigosintetico.llmport.runtime.infrastructure;

import com.codigosintetico.llmport.runtime.application.RuntimeJournal;
import com.codigosintetico.llmport.runtime.domain.MemoryGauge;
import com.codigosintetico.llmport.runtime.domain.RuntimeSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class Slf4jRuntimeJournal implements RuntimeJournal {

    private static final Logger LOG = LoggerFactory.getLogger("runtime.jvm");

    @Override
    public void started(RuntimeSnapshot snapshot) {
        LOG.atInfo().setMessage("runtime.started")
                .addKeyValue("processors", snapshot.machine().processors())
                .addKeyValue("machineMb", snapshot.machine().memoryMb())
                .addKeyValue("heapMaxMb", snapshot.heap().maxMb())
                .addKeyValue("containerLimitMb", limitOf(snapshot.container()))
                .addKeyValue("javaVersion", Runtime.version()).log();
    }

    @Override
    public void underPressure(RuntimeSnapshot snapshot, double threshold) {
        LOG.atWarn().setMessage("runtime.memory_pressure")
                .addKeyValue("thresholdPercent", Math.round(threshold * 100))
                .addKeyValue("heapUsedMb", snapshot.heap().usedMb()).addKeyValue("heapMaxMb", snapshot.heap().maxMb())
                .addKeyValue("containerUsedMb", snapshot.container().usedMb())
                .addKeyValue("containerLimitMb", limitOf(snapshot.container())).log();
    }

    private static Object limitOf(MemoryGauge container) {
        if (!container.measured()) {
            return "not-in-a-container";
        }
        return container.bounded() ? container.maxMb() : "unlimited";
    }
}
