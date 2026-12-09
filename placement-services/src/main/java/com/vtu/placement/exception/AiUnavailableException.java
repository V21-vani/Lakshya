package com.vtu.placement.exception;

/**
 * Thrown by an AI client when the AI provider cannot give an answer (no key, timeout, rate limit,
 * HTTP error, empty reply). GuidanceService catches it and switches to the rule-based fallback, so
 * this exception never reaches the HTTP client.
 */
public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(String message) {
        super(message);
    }

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
