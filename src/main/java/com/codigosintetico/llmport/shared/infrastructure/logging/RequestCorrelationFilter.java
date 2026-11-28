package com.codigosintetico.llmport.shared.infrastructure.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestCorrelationFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-Request-Id";
    private static final String KEY = "requestId";
    private static final Pattern WELL_FORMED = Pattern.compile("[A-Za-z0-9._-]{8,64}");
    private static final Logger LOG = LoggerFactory.getLogger("http.access");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long startedAt = System.nanoTime();
        response.setHeader(HEADER, correlate(request));
        try {
            chain.doFilter(request, response);
        } finally {
            access(request, response, Duration.ofNanos(System.nanoTime() - startedAt));
            MDC.remove(KEY);
        }
    }

    private static String correlate(HttpServletRequest request) {
        String offered = request.getHeader(HEADER);
        boolean usable = offered != null && WELL_FORMED.matcher(offered).matches();
        String requestId = usable ? offered : UUID.randomUUID().toString();
        MDC.put(KEY, requestId);
        return requestId;
    }

    private static void access(HttpServletRequest request, HttpServletResponse response, Duration elapsed) {
        boolean routineRead = "GET".equals(request.getMethod()) && response.getStatus() < 400;
        LOG.atLevel(routineRead ? Level.DEBUG : Level.INFO).setMessage("http.request")
                .addKeyValue("method", request.getMethod()).addKeyValue("path", request.getRequestURI())
                .addKeyValue("status", response.getStatus()).addKeyValue("durationMs", elapsed.toMillis()).log();
    }
}
