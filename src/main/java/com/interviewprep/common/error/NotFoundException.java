package com.interviewprep.common.error;

import org.springframework.http.HttpStatus;

/** Thrown when a requested resource does not exist. Mapped to 404. */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "Resource not found", message);
    }
}
