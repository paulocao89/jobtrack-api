package com.paulocao.jobtrack.common;

/** Thrown for requests that are well-formed but not allowed (e.g. an unsupported sort field). Mapped to HTTP 400. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
