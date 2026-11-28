package com.codigosintetico.llmport.runtime.application;

import com.codigosintetico.llmport.runtime.domain.RuntimeSnapshot;

public final class RuntimeService {

    private final RuntimeProbe probe;
    private final RuntimeJournal journal;
    private final double pressureThreshold;

    public RuntimeService(RuntimeProbe probe, RuntimeJournal journal, double pressureThreshold) {
        this.probe = probe;
        this.journal = journal;
        this.pressureThreshold = pressureThreshold;
    }

    public RuntimeSnapshot current() {
        return probe.read();
    }

    public void announceStart() {
        journal.started(probe.read());
    }

    public void warnIfUnderPressure() {
        RuntimeSnapshot now = probe.read();
        if (now.underPressure(pressureThreshold)) {
            journal.underPressure(now, pressureThreshold);
        }
    }
}
