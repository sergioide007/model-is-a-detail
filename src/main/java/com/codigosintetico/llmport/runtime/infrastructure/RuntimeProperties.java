package com.codigosintetico.llmport.runtime.infrastructure;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("runtime")
public record RuntimeProperties(Duration streamEvery, Duration longestStream, Duration watchEvery,
        double pressureThreshold) {
}
