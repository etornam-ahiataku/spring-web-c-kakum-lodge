package com.kakum.lodge.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One immutable entry in a booking's history: what the booking looked like right after
 * (or, for CANCELLED, right before) the change. {@code totalPrice} is null when the change
 * did not price the stay (front-desk bookings are not priced today).
 */
public record BookingEvent(long sequence, BookingEventType type, BookingSource source,
                           Instant occurredAt, Booking snapshot, BigDecimal totalPrice) {

    public Long bookingId() { return snapshot.getId(); }
}
