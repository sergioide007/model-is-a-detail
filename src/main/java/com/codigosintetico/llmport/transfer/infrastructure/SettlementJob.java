package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.transfer.application.SettleApprovedTransfers;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class SettlementJob {

    private static final Logger LOG = LoggerFactory.getLogger("batch.settlement");

    private final SettleApprovedTransfers settleApprovedTransfers;

    SettlementJob(SettleApprovedTransfers settleApprovedTransfers) {
        this.settleApprovedTransfers = settleApprovedTransfers;
    }

    @Scheduled(cron = "${transfer.settlement-cron}")
    void settleTheDay() {
        settleNow("cron");
    }

    int settleNow(String trigger) {
        long started = System.nanoTime();
        int processed = settleApprovedTransfers.run();
        LOG.atInfo().setMessage("batch.run").addKeyValue("trigger", trigger).addKeyValue("processed", processed)
                .addKeyValue("elapsedMs", Duration.ofNanos(System.nanoTime() - started).toMillis()).log();
        return processed;
    }
}
