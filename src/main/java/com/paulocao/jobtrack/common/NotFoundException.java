package com.paulocao.jobtrack.common;

/** Thrown when a resource doesn't exist (or isn't yours). Mapped to HTTP 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
