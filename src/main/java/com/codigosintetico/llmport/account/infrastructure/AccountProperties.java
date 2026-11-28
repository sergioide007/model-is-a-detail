package com.codigosintetico.llmport.account.infrastructure;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("account")
public record AccountProperties(@DefaultValue List<Seed> seeds) {

    public record Seed(String id, String holder, String owner, BigDecimal balance, String currency) {
    }
}
