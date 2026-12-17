package com.interviewprep.common.error;

import org.springframework.http.HttpStatus;

/**
 * Base for errors that know their own HTTP status. {@link GlobalExceptionHandler} turns any subclass
 * into a ProblemDetail, so a feature can add a new error type (413, 415, 429...) without touching
 * the shared handler.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String title;

    public ApiException(HttpStatus status, String title, String detail) {
        super(detail);
        this.status = status;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }
}
