package com.codigosintetico.llmport.usage.domain;

import com.codigosintetico.llmport.llm.domain.TokenUsage;
import java.math.BigDecimal;

public record Price(BigDecimal inputPerMillion, BigDecimal outputPerMillion) {

    public static final Price FREE = new Price(BigDecimal.ZERO, BigDecimal.ZERO);
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

    public BigDecimal costOf(TokenUsage tokens) {
        BigDecimal input = inputPerMillion.multiply(BigDecimal.valueOf(tokens.input()));
        BigDecimal output = outputPerMillion.multiply(BigDecimal.valueOf(tokens.output()));
        return input.add(output).divide(MILLION);
    }
}
