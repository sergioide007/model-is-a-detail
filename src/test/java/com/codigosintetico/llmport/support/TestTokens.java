package com.codigosintetico.llmport.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TestTokens {

    public static final String ISSUER = "urn:model-is-a-detail:test-issuer";
    public static final String AUDIENCE = "screened-transfers-api";
    private static final Map<String, String> OWNERS = Map.of("PE-001", "rosa", "PE-002", "tornillo", "PE-003", "luis");
    private static final RSAPrivateKey ISSUER_KEY = privateKey("/security/test-only-issuer.key");

    private TestTokens() {
    }

    public static String customer(String user) {
        return token(user, "customer").signed();
    }

    public static String ownerOf(String accountId) {
        return customer(OWNERS.get(accountId));
    }

    public static String analyst(String user) {
        return token(user, "compliance_analyst").signed();
    }

    public static String operations(String user) {
        return token(user, "operations").signed();
    }

    public static String staff() {
        return token("ana.torres", "compliance_analyst", "operations").signed();
    }

    public static Token token(String user, String... roles) {
        return new Token(user, List.of(roles), ISSUER, AUDIENCE, Instant.now().plus(Duration.ofMinutes(5)));
    }

    public static RSAPrivateKey anotherKey() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return (RSAPrivateKey) generator.generateKeyPair().getPrivate();
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static RSAPrivateKey privateKey(String resource) {
        try (InputStream pem = TestTokens.class.getResourceAsStream(resource)) {
            String base64 = new String(pem.readAllBytes()).replaceAll("-----[A-Z ]+-----|\\s", "");
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64));
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(spec);
        } catch (IOException | GeneralSecurityException unreadable) {
            throw new IllegalStateException("cannot read " + resource, unreadable);
        }
    }

    public record Token(String user, List<String> roles, String issuer, String audience, Instant expiresAt) {

        public Token fromIssuer(String other) {
            return new Token(user, roles, other, audience, expiresAt);
        }

        public Token forAudience(String other) {
            return new Token(user, roles, issuer, other, expiresAt);
        }

        public Token expiredAt(Instant when) {
            return new Token(user, roles, issuer, audience, when);
        }

        public String signed() {
            return signedWith(ISSUER_KEY);
        }

        public String signedWith(RSAPrivateKey key) {
            try {
                SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), claims());
                jwt.sign(new RSASSASigner(key));
                return jwt.serialize();
            } catch (JOSEException unsignable) {
                throw new IllegalStateException(unsignable);
            }
        }

        public String unsigned() {
            return new PlainJWT(claims()).serialize();
        }

        private JWTClaimsSet claims() {
            return new JWTClaimsSet.Builder().issuer(issuer).audience(audience).subject(UUID.randomUUID().toString())
                    .claim("preferred_username", user).claim("realm_access", Map.of("roles", roles))
                    .issueTime(Date.from(expiresAt.minus(Duration.ofMinutes(5)))).expirationTime(Date.from(expiresAt))
                    .jwtID(UUID.randomUUID().toString()).build();
        }
    }
}
