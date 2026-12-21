package com.kakum.lodge.model;

import com.kakum.lodge.pricing.Quote;

import java.time.Instant;

/**
 * Remembers the outcome of the first successful guest-booking request for one
 * Idempotency-Key, so a retry gets exactly the same answer instead of a second booking.
 *
 * @param fingerprint identifies the request body + cabin, to detect a key reused for a different request
 * @param booking     the booking as it was created (immutable snapshot)
 */
public record IdempotencyRecord(String key, String fingerprint, Booking booking, String cabinName,
                                Quote quote, Instant createdAt) {
}
