package com.kakum.lodge.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Whether a stay could be booked right now, and what it would cost. Contains no other guests'
 * details, only which nights are taken.
 */
@Schema(description = "Availability and price quote for a stay. A snapshot, not a hold.")
public record AvailabilityResponse(
        Long cabinId,
        String cabinName,
        @Schema(description = "Maximum guests the cabin sleeps") int sleeps,
        LocalDate checkIn,
        LocalDate checkOut,
        Integer guests,
        @Schema(description = "true if a booking for exactly this request would succeed now") boolean available,
        @Schema(description = "Why not, if available is false") List<UnavailableReason> reasons,
        @Schema(description = "Nights in the requested range that are already booked") List<LocalDate> unavailableNights,
        int nights,
        @Schema(description = "Price of each night, from the same pricing the booking uses") List<NightlyRateResponse> priceBreakdown,
        @Schema(description = "What the booking would cost if made now", example = "2700.00") BigDecimal totalPrice) {

    public enum UnavailableReason { DATES_TAKEN, OVER_CAPACITY }
}
