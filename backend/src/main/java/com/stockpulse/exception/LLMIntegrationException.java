package com.stockpulse.exception;

public class LLMIntegrationException extends RuntimeException {
    public LLMIntegrationException(String message) {
        super(message);
    }

    public LLMIntegrationException(String message, Throwable cause) {
        super(message, cause);
    }
}
