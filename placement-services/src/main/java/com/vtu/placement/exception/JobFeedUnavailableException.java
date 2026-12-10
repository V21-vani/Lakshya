package com.vtu.placement.exception;

/**
 * Thrown by a job-feed client when the job API cannot answer (no key, bad key, quota used up,
 * timeout, server error). JobSearchService catches it and answers with saved (cached) results or
 * an explanatory note, so it never reaches the HTTP client as a 500.
 */
public class JobFeedUnavailableException extends RuntimeException {

    public JobFeedUnavailableException(String message) {
        super(message);
    }

    public JobFeedUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
