package dev.sbomwatch.common.web;

import org.springframework.http.HttpStatus;

/** An expected failure with a status and a message that is safe to show to the caller. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
