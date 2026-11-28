package com.codigosintetico.llmport.shared.infrastructure.security;

import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.shared.application.Role;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

final class CallerArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Caller.class;
    }

    @Override
    public Caller resolveArgument(MethodParameter parameter, ModelAndViewContainer model, NativeWebRequest request,
            WebDataBinderFactory binders) {
        Authentication authenticated = SecurityContextHolder.getContext().getAuthentication();
        return new Caller(authenticated.getName(), rolesOf(authenticated));
    }

    private static Set<Role> rolesOf(Authentication authenticated) {
        return authenticated.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .map(authority -> authority.substring(CallerTokenConverter.ROLE_PREFIX.length()))
                .map(Role::named).flatMap(Optional::stream).collect(Collectors.toSet());
    }
}
