package com.codigosintetico.llmport.shared.infrastructure;

/**
 * Per-request context that adapters and logs can read without passing it through every signature.
 * ScopedValue (final in Java 25, JEP 506) fits virtual threads better than ThreadLocal: it is immutable, it exists
 * only inside the scope that bound it, and threads forked with StructuredTaskScope inherit it. A plain
 * Thread.ofVirtual().start(...) does NOT inherit it (checked): pass the value in, or fork with a structured scope.
 */
public final class RequestContext {

    public static final ScopedValue<String> CORRELATION_ID = ScopedValue.newInstance();

    private RequestContext() {
    }

    public static String correlationId() {
        return CORRELATION_ID.orElse("-");
    }
}
