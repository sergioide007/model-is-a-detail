package com.codigosintetico.llmport.transfer.infrastructure;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SettlementController {

    private final SettlementJob settlement;

    SettlementController(SettlementJob settlement) {
        this.settlement = settlement;
    }

    @PostMapping("/settlements")
    @Operation(summary = "Run the settlement batch now",
            description = "The same job the cron runs at 23:00. Settles APPROVED transfers in chunks, one "
                    + "transaction per chunk. Held transfers are not touched.")
    SettlementRun runNow() {
        return new SettlementRun(settlement.settleNow("api"));
    }

    record SettlementRun(int transfersProcessed) {
    }
}
