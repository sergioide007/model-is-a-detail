package com.codigosintetico.llmport.llm.application.dto;

public record LlmError(Category category, String code, String message, boolean isRetryable) {

    public enum Category {
        TRANSIENT,
        VALIDATION,
        BUSINESS,
        PERMISSION
    }

    public static LlmError transientError(String code, String message) {
        return new LlmError(Category.TRANSIENT, code, message, true);
    }

    public static LlmError validationError(String code, String message) {
        return new LlmError(Category.VALIDATION, code, message, false);
    }

    public static LlmError businessError(String code, String message) {
        return new LlmError(Category.BUSINESS, code, message, false);
    }

    public static LlmError permissionError(String code, String message) {
        return new LlmError(Category.PERMISSION, code, message, false);
    }
}
