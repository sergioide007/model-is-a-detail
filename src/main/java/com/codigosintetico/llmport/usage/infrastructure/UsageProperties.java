package com.codigosintetico.llmport.usage.infrastructure;

import com.codigosintetico.llmport.usage.domain.Price;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("usage")
public record UsageProperties(BigDecimal monthlyBudgetUsd, @DefaultValue Map<String, Price> prices) {
}
