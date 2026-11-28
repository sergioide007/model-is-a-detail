package com.codigosintetico.llmport.llm.domain.exception;

public class AgentDomainException extends RuntimeException {

    public AgentDomainException(String message) {
        super(message);
    }

    public AgentDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
