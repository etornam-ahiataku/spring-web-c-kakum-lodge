package com.kakum.lodge.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** The confirmation a guest receives. Identical on a retried (replayed) request. */
@Schema(description = "A confirmed guest booking, priced night by night")
public record GuestBookingResponse(
        @Schema(example = "3") Long id,
        @Schema(example = "2") Long cabinId,
        @Schema(example = "Riverside") String cabinName,
        LocalDate checkIn,
        LocalDate checkOut,
        @Schema(example = "3") int nights,
        @Schema(example = "3") int guests,
        String guestName,
        String phone,
        @Schema(description = "Price of each night; with seasonal pricing the rates can differ per night")
        List<NightlyRateResponse> priceBreakdown,
        @Schema(example = "2700.00") BigDecimal totalPrice,
        Instant bookedAt) {
}
