package com.kakum.lodge.controller;

import com.kakum.lodge.dto.AvailabilityQuery;
import com.kakum.lodge.dto.AvailabilityResponse;
import com.kakum.lodge.service.GuestBookingService;
import com.kakum.lodge.web.ApiErrorExamples;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Guest bookings")
public class AvailabilityController {

    private final GuestBookingService service;

    public AvailabilityController(GuestBookingService service) { this.service = service; }

    @GetMapping("/api/cabins/{cabinId}/availability")
    @Operation(summary = "Check availability and get a price quote (books nothing)",
            description = """
                    Answers "can I book this, and what will it cost?" with one safe, repeatable GET, using the same rules
                    and pricing as the booking itself. Unavailable stays are still 200 with available=false and the
                    reasons, because the question was answered. The result is a snapshot, not a hold.""")
    @ApiResponse(responseCode = "200", description = "The answer, available or not")
    @ApiResponse(responseCode = "400", description = "Missing or invalid dates or guests, with field-level detail",
            content = @Content(schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiErrorExamples.VALIDATION)))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiErrorExamples.CABIN_NOT_FOUND)))
    public AvailabilityResponse availability(@PathVariable Long cabinId, @Valid @ParameterObject AvailabilityQuery query) {
        return service.checkAvailability(cabinId, query);
    }
}
