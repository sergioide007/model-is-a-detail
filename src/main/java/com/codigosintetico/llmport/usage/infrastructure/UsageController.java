package com.codigosintetico.llmport.usage.infrastructure;

import com.codigosintetico.llmport.usage.application.SpendingService;
import com.codigosintetico.llmport.usage.domain.UsageSummary;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class UsageController {

    private final SpendingService spending;

    UsageController(SpendingService spending) {
        this.spending = spending;
    }

    @GetMapping("/usage/summary")
    @Operation(summary = "Spend of the current month",
            description = "From 80% of the budget calls are downgraded to FAST; at 100% no provider is called")
    UsageSummary summaryOfThisMonth() {
        return spending.summaryOfThisMonth();
    }
}
