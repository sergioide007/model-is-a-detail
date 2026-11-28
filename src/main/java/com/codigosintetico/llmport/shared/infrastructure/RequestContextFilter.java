package com.codigosintetico.llmport.shared.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Binds the correlation id for the whole request and echoes it, so the UI, the logs and a k6 run can be matched. */
@Component("correlationContextFilter")
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestContextFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-Correlation-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String id = resolveId(request.getHeader(HEADER));
        response.setHeader(HEADER, id);
        runWithId(id, request, response, chain);
    }

    private static String resolveId(String incoming) {
        if (incoming == null || incoming.isBlank() || incoming.length() > 64) {
            return UUID.randomUUID().toString();
        }
        return incoming;
    }

    private static void runWithId(String id, HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Failure failure = new Failure();
        ScopedValue.where(RequestContext.CORRELATION_ID, id).run(() -> forward(req, res, chain, failure));
        failure.rethrow();
    }

    private static void forward(HttpServletRequest req, HttpServletResponse res, FilterChain chain, Failure failure) {
        try {
            chain.doFilter(req, res);
        } catch (IOException | ServletException cause) {
            failure.cause = cause;
        }
    }

    private static final class Failure {
        private Exception cause;

        void rethrow() throws ServletException, IOException {
            if (cause instanceof IOException io) {
                throw io;
            }
            if (cause instanceof ServletException servlet) {
                throw servlet;
            }
        }
    }
}
