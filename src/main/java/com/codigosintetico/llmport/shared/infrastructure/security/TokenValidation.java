package com.codigosintetico.llmport.shared.infrastructure.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.util.StringUtils;

@Configuration
class TokenValidation {

    private static final String NO_ISSUER = "No token issuer configured. Set security.issuer and either "
            + "security.jwk-set-uri (profile keycloak) or security.public-key-location (profile dev-issuer). "
            + "The API does not start unauthenticated.";

    @Bean
    JwtDecoder jwtDecoder(SecurityProperties security, ResourceLoader resources) {
        requireText(security.issuer());
        NimbusJwtDecoder decoder = StringUtils.hasText(security.publicKeyLocation())
                ? NimbusJwtDecoder.withPublicKey(publicKeyAt(resources, security.publicKeyLocation())).build()
                : NimbusJwtDecoder.withJwkSetUri(requireText(security.jwkSetUri())).build();
        decoder.setJwtValidator(validatorFor(security));
        return decoder;
    }

    private static OAuth2TokenValidator<Jwt> validatorFor(SecurityProperties security) {
        return new DelegatingOAuth2TokenValidator<>(List.of(
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtTimestampValidator(security.clockSkew()),
                new JwtIssuerValidator(security.issuer()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        audience -> audience != null && audience.contains(security.audience())),
                new JwtClaimValidator<String>(security.principalClaim(), StringUtils::hasText)));
    }

    private static RSAPublicKey publicKeyAt(ResourceLoader resources, String location) {
        try (InputStream pem = resources.getResource(location).getInputStream()) {
            return RsaKeyConverters.x509().convert(pem);
        } catch (IOException unreadable) {
            throw new IllegalStateException("Cannot read the issuer public key at " + location, unreadable);
        }
    }

    private static String requireText(String value) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(NO_ISSUER);
        }
        return value;
    }
}
