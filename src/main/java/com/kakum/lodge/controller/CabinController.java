package com.kakum.lodge.controller;

import com.kakum.lodge.dto.CabinRequest;
import com.kakum.lodge.dto.CabinResponse;
import com.kakum.lodge.service.CabinService;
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
@Tag(name = "Cabins", description = "Front desk: manage cabins")
@RequestMapping("/api/cabins")
public class CabinController {

    private final CabinService service;

    public CabinController(CabinService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "List the cabins")
    @ApiResponse(responseCode = "200", description = "All cabins, by id")
    public List<CabinResponse> list() { return service.list(); }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch one cabin")
    @ApiResponse(responseCode = "200", description = "The cabin")
    @ApiResponse(responseCode = "400", description = "The id is not a number",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.CABIN_NOT_FOUND)))
    public CabinResponse get(@PathVariable Long id) { return service.get(id); }

    @PostMapping
    @Operation(summary = "Add a cabin")
    @ApiResponse(responseCode = "201", description = "Created",
            headers = @Header(name = "Location", description = "URI of the created resource", schema = @Schema(type = "string", format = "uri")))
    @ApiResponse(responseCode = "400", description = "Invalid cabin, with field-level detail",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.VALIDATION)))
    public ResponseEntity<CabinResponse> create(@Valid @RequestBody CabinRequest request) {
        CabinResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a cabin")
    @ApiResponse(responseCode = "200", description = "The updated cabin")
    @ApiResponse(responseCode = "400", description = "Invalid cabin, with field-level detail",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.VALIDATION)))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.CABIN_NOT_FOUND)))
    public CabinResponse update(@PathVariable Long id, @Valid @RequestBody CabinRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove a cabin")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "400", description = "The id is not a number",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "No cabin with this id",
            content = @Content(schema = @Schema(implementation = ApiError.class), examples = @ExampleObject(value = ApiErrorExamples.CABIN_NOT_FOUND)))
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
