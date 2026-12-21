package com.kakum.lodge.exception;

/**
 * The request is valid but collides with the current state of the server
 * (dates already booked, or an Idempotency-Key reused for a different request).
 * Mapped to 409 Conflict by the global handler.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) { super(message); }
}
