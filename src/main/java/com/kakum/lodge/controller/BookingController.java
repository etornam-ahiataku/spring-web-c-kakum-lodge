package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingRequest;
import com.kakum.lodge.dto.BookingResponse;
import com.kakum.lodge.service.BookingService;
import com.kakum.lodge.web.ApiErrorExamples;
import com.kakum.lodge.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@Tag(name = "Bookings (front desk)", description = "Front desk: manage bookings. Not retry-safe and no overlap check; guest apps should use POST /api/cabins/{cabinId}/bookings")
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "List bookings, optionally for one cabin")
    @ApiResponse(responseCode = "200", description = "Bookings, by id")
    @ApiResponse(responseCode = "400", description = "cabinId is not a number",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<BookingResponse> list(@RequestParam(required = false) Long cabinId) {
        return service.list(cabinId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch one booking")
    @ApiResponse(responseCode = "200", description = "The booking")
    @ApiResponse(responseCode = "400", description = "The id is not a number",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No booking with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.BOOKING_NOT_FOUND)))
    public BookingResponse get(@PathVariable Long id) { return service.get(id); }

    @PostMapping
    @Operation(summary = "Make a booking (front desk)")
    @ApiResponse(responseCode = "201", description = "Created",
            headers = @Header(name = "Location", description = "URI of the created resource", schema = @Schema(type = "string", format = "uri")))
    @ApiResponse(responseCode = "400", description = "Invalid booking, with field-level detail, or checkOut not after checkIn",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.VALIDATION)))
    @ApiResponse(responseCode = "404", description = "No cabin with this cabinId",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.CABIN_NOT_FOUND)))
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingRequest request) {
        BookingResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a booking")
    @ApiResponse(responseCode = "200", description = "The updated booking")
    @ApiResponse(responseCode = "400", description = "Invalid booking, with field-level detail, or checkOut not after checkIn",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.VALIDATION)))
    @ApiResponse(responseCode = "404", description = "No booking with this id, or no cabin with this cabinId",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.BOOKING_NOT_FOUND)))
    public BookingResponse update(@PathVariable Long id, @Valid @RequestBody BookingRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancel a booking")
    @ApiResponse(responseCode = "204", description = "Cancelled; the booking's history is kept")
    @ApiResponse(responseCode = "400", description = "The id is not a number",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No booking with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.BOOKING_NOT_FOUND)))
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
