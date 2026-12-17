package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingEventResponse;
import com.kakum.lodge.service.BookingHistoryService;
import com.kakum.lodge.web.ApiErrorExamples;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Booking history", description = "Append-only record of every change to a booking")
public class BookingHistoryController {

    private final BookingHistoryService service;

    public BookingHistoryController(BookingHistoryService service) { this.service = service; }

    @GetMapping("/api/bookings/{id}/history")
    @Operation(summary = "Reconstruct a booking's history",
            description = "Every change (CREATED, UPDATED, CANCELLED), oldest first, with who made it and the price at the time. "
                    + "Still available after the booking is cancelled. Bookings created before history was introduced return an empty list.")
    @ApiResponse(responseCode = "200", description = "The booking's events, oldest first")
    @ApiResponse(responseCode = "400", description = "The id is not a number",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No booking has ever had this id",
            content = @Content(schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiErrorExamples.BOOKING_NOT_FOUND)))
    public List<BookingEventResponse> history(@PathVariable Long id) {
        return service.historyOf(id);
    }
}
