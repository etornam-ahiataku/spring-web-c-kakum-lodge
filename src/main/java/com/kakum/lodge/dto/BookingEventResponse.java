package com.kakum.lodge.dto;

import com.kakum.lodge.model.BookingEventType;
import com.kakum.lodge.model.BookingSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** One entry of a booking's history, as the API exposes it. */
public record BookingEventResponse(long sequence, BookingEventType type, BookingSource source, Instant occurredAt,
                                   Long bookingId, Long cabinId, LocalDate checkIn, LocalDate checkOut,
                                   int guests, String guestName, String phone, BigDecimal totalPrice) {
}
