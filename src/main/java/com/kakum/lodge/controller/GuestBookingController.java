package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingResponse;
import com.kakum.lodge.dto.GuestBookingRequest;
import com.kakum.lodge.dto.GuestBookingResponse;
import com.kakum.lodge.service.BookingOutcome;
import com.kakum.lodge.service.GuestBookingService;
import com.kakum.lodge.web.ApiErrorExamples;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

import static com.kakum.lodge.service.GuestBookingService.IDEMPOTENCY_HEADER;

/** HTTP only: read the request, call the service, shape the 201. No business rules here. */
@RestController
@RequestMapping("/api/cabins/{cabinId}/bookings")
@Tag(name = "Guest bookings", description = "A cabin's bookings: retry-safe creation by a guest's app, and listing")
public class GuestBookingController {

    public static final String REPLAYED_HEADER = "Idempotent-Replayed";

    private final GuestBookingService service;

    public GuestBookingController(GuestBookingService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "List the bookings of a cabin",
            description = "All bookings of this cabin, guest and front desk, in the same representation as "
                    + "GET /api/bookings/{id} (the Location of a created booking). Includes guest contact details: "
                    + "a front-desk read that needs authentication before production.")
    @ApiResponse(responseCode = "200", description = "The cabin's bookings, by id")
    @ApiResponse(responseCode = "400", description = "The cabin id is not a number",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiErrorExamples.CABIN_NOT_FOUND)))
    public List<BookingResponse> list(@PathVariable Long cabinId) {
        return service.bookingsOf(cabinId);
    }

    @PostMapping
    @Operation(summary = "Book a cabin (safe to retry)",
            description = """
                    Creates a booking for the cabin and date range. Send a new Idempotency-Key (a UUID) per booking
                    attempt and the **same key on every retry**: a retry returns the original 201 with the same
                    booking id and `Idempotent-Replayed: true`, and never creates a second booking.
                    Dates are a half-open range: the guest stays the nights from checkIn up to, not including, checkOut.""")
    @ApiResponse(responseCode = "201", description = "Booked, or a replay of an earlier identical request with this key",
            headers = {
                    @Header(name = "Location", description = "URI of the booking", schema = @Schema(type = "string", format = "uri")),
                    @Header(name = IDEMPOTENCY_HEADER, description = "Echo of the key sent", schema = @Schema(type = "string")),
                    @Header(name = REPLAYED_HEADER, description = "true if this response replays an earlier request",
                            schema = @Schema(type = "boolean"))})
    @ApiResponse(responseCode = "400", description = "Invalid body, missing or malformed Idempotency-Key, or more guests than the cabin sleeps",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = {
                    @ExampleObject(name = "validation", value = ApiErrorExamples.VALIDATION),
                    @ExampleObject(name = "missing key", value = ApiErrorExamples.MISSING_KEY),
                    @ExampleObject(name = "over capacity", value = ApiErrorExamples.OVER_CAPACITY),
                    @ExampleObject(name = "malformed JSON", value = ApiErrorExamples.MALFORMED)}))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(value = ApiErrorExamples.CABIN_NOT_FOUND)))
    @ApiResponse(responseCode = "409", description = "The cabin is already booked for some of these nights, or the key was used for a different request",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = {
                    @ExampleObject(name = "dates taken", value = ApiErrorExamples.DATES_TAKEN),
                    @ExampleObject(name = "key reused", value = ApiErrorExamples.KEY_REUSED)}))
    public ResponseEntity<GuestBookingResponse> book(
            @PathVariable Long cabinId,
            @Parameter(in = ParameterIn.HEADER, required = true,
                    description = "Client-generated key for this booking attempt (UUID recommended); reuse it on retries",
                    schema = @Schema(type = "string", pattern = "^[A-Za-z0-9_-]{8,64}$", minLength = 8, maxLength = 64))
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody GuestBookingRequest request) {

        BookingOutcome outcome = service.book(cabinId, idempotencyKey, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/bookings/{id}").buildAndExpand(outcome.booking().id()).toUri();
        return ResponseEntity.created(location)
                .header(IDEMPOTENCY_HEADER, idempotencyKey)
                .header(REPLAYED_HEADER, String.valueOf(outcome.replayed()))
                .body(outcome.booking());
    }
}
