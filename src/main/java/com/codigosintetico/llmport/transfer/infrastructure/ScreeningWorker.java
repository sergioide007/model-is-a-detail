package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.transfer.application.ScreenReceivedTransfers;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ScreeningWorker {

    private static final Logger LOG = LoggerFactory.getLogger("worker.screening");

    private final ScreenReceivedTransfers screenReceivedTransfers;

    ScreeningWorker(ScreenReceivedTransfers screenReceivedTransfers) {
        this.screenReceivedTransfers = screenReceivedTransfers;
    }

    @Scheduled(fixedDelayString = "${transfer.screening-poll-interval}")
    void screenWhatWasReceived() {
        long started = System.nanoTime();
        long screened = screenReceivedTransfers.run();
        if (screened > 0) {
            LOG.atInfo().setMessage("worker.cycle").addKeyValue("screened", screened)
                    .addKeyValue("elapsedMs", Duration.ofNanos(System.nanoTime() - started).toMillis()).log();
        }
    }
}
