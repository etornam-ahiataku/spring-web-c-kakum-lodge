package com.kakum.lodge.dto;

import com.kakum.lodge.validation.StayDates;
import com.kakum.lodge.validation.ValidStayDates;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Query parameters of the availability check. Same date rules as a booking. */
@ValidStayDates
public record AvailabilityQuery(
        @Schema(description = "First night", example = "2027-01-08") @NotNull @FutureOrPresent LocalDate checkIn,
        @Schema(description = "Departure day, after checkIn", example = "2027-01-11") @NotNull LocalDate checkOut,
        @Schema(description = "Optional; if given, the cabin's capacity is checked too", example = "3") @Min(1) Integer guests)
        implements StayDates {
}
