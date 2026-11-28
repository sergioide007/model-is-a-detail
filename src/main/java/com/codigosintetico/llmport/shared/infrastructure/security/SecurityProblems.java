package com.codigosintetico.llmport.shared.infrastructure.security;

import com.codigosintetico.llmport.shared.infrastructure.logging.PrivateData;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

final class SecurityProblems implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final Logger LOG = LoggerFactory.getLogger("security");
    private static final String BODY = "{\"title\":\"%s\",\"status\":%d,\"detail\":\"%s\"}";

    private final BearerTokenAuthenticationEntryPoint unauthenticated = new BearerTokenAuthenticationEntryPoint();
    private final BearerTokenAccessDeniedHandler forbidden = new BearerTokenAccessDeniedHandler();

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException failure)
            throws IOException, ServletException {
        unauthenticated.commence(request, response, failure);
        report("security.unauthenticated", request, failure.getMessage());
        write(response, HttpStatus.UNAUTHORIZED, "A valid bearer token is required");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException denied)
            throws IOException, ServletException {
        forbidden.handle(request, response, denied);
        report("security.forbidden", request, "the roles in the token do not allow this operation");
        write(response, HttpStatus.FORBIDDEN, "The token does not grant this operation");
    }

    private static void report(String event, HttpServletRequest request, String reason) {
        LOG.atWarn().setMessage(event).addKeyValue("method", request.getMethod())
                .addKeyValue("path", request.getRequestURI()).addKeyValue("reason", PrivateData.freeText(reason)).log();
    }

    private static void write(HttpServletResponse response, HttpStatus status, String detail) throws IOException {
        response.setContentType("application/problem+json");
        response.getWriter().write(BODY.formatted(status.getReasonPhrase(), status.value(), detail));
    }
}
