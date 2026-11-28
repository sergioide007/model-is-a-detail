package com.codigosintetico.llmport.screening.infrastructure;

import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.shared.domain.Money;
import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("screening")
public record ScreeningProperties(BigDecimal reviewThreshold, BigDecimal standardThreshold, String currency) {

    ScreeningPolicy toPolicy() {
        return new ScreeningPolicy(new Money(reviewThreshold, currency), new Money(standardThreshold, currency));
    }
}
