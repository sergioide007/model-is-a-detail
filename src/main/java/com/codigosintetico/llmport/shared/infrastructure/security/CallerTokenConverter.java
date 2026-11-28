package com.codigosintetico.llmport.shared.infrastructure.security;

import com.codigosintetico.llmport.shared.application.Role;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

final class CallerTokenConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    static final String ROLE_PREFIX = "ROLE_";

    private final String principalClaim;

    CallerTokenConverter(String principalClaim) {
        this.principalClaim = principalClaim;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        List<GrantedAuthority> authorities = rolesIn(jwt).stream()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role.name())).toList();
        return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString(principalClaim));
    }

    private static List<Role> rolesIn(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        Object roles = realmAccess == null ? List.of() : realmAccess.getOrDefault("roles", List.of());
        Collection<?> names = roles instanceof Collection<?> listed ? listed : List.of();
        return names.stream().map(String::valueOf).map(Role::named).flatMap(Optional::stream).toList();
    }
}
