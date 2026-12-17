package com.interviewprep.common.error;

import org.springframework.http.HttpStatus;

/** Thrown when a request clashes with the current state of a resource. Mapped to 409. */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "Conflict", message);
    }
}
