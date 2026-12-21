package com.kakum.lodge.dto;

import com.kakum.lodge.validation.StayDates;
import com.kakum.lodge.validation.ValidStayDates;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** What a guest's app sends to book a cabin. The cabin comes from the URI, not the body. */
@ValidStayDates
@Schema(description = "A guest's request to book a cabin for a date range")
public record GuestBookingRequest(
        @Schema(description = "First night of the stay", example = "2027-01-08")
        @NotNull @FutureOrPresent LocalDate checkIn,

        @Schema(description = "Departure day (not a night of the stay); must be after checkIn", example = "2027-01-11")
        @NotNull LocalDate checkOut,

        @Schema(description = "Number of guests; must not exceed the cabin's capacity", example = "3")
        @NotNull @Min(1) Integer guests,

        @Schema(example = "Nana Asante")
        @NotBlank @Size(max = 100) String guestName,

        @Schema(description = "Contact phone, digits with optional leading +", example = "0277001122")
        @NotBlank @Pattern(regexp = "^\\+?[0-9]{9,15}$", message = "must be 9 to 15 digits, optionally starting with +")
        String phone) implements StayDates {
}
