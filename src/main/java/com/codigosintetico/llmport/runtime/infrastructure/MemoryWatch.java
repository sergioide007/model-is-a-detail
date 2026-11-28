package com.codigosintetico.llmport.runtime.infrastructure;

import com.codigosintetico.llmport.runtime.application.RuntimeService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class MemoryWatch {

    private final RuntimeService runtime;

    MemoryWatch(RuntimeService runtime) {
        this.runtime = runtime;
    }

    @Scheduled(fixedDelayString = "${runtime.watch-every}")
    void warnBeforeTheContainerIsKilled() {
        runtime.warnIfUnderPressure();
    }
}
