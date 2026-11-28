package com.codigosintetico.llmport.usage.domain;

import java.math.BigDecimal;

public record UsageSummary(BigDecimal spentUsd, BigDecimal budgetUsd, int calls) {
}
