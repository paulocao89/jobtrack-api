package com.paulocao.jobtrack.common;

/** Thrown when a request clashes with existing data (e.g. username taken). Mapped to HTTP 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
