package com.kakum.lodge.service;

import com.kakum.lodge.dto.GuestBookingResponse;

/**
 * What the service tells the controller: the booking, and whether this was a replay of an
 * earlier request with the same Idempotency-Key (true) or a newly created booking (false).
 */
public record BookingOutcome(GuestBookingResponse booking, boolean replayed) {
}
