package com.codigosintetico.llmport.shared.infrastructure.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("security")
public record SecurityProperties(String issuer, String audience, String principalClaim, String jwkSetUri,
        String publicKeyLocation, Duration clockSkew) {
}
