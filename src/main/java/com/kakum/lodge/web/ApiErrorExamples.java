package com.kakum.lodge.web;

/** Example error bodies for the OpenAPI description. All use the one {@code ApiError} shape. */
public final class ApiErrorExamples {

    private ApiErrorExamples() {}

    public static final String VALIDATION = """
            {"timestamp":"2026-12-17T12:00:00Z","status":400,"error":"Bad Request","message":"Invalid request",
             "fields":{"checkOut":"must be after checkIn","guests":"must be greater than or equal to 1"}}""";

    public static final String MISSING_KEY = """
            {"timestamp":"2026-12-17T12:00:00Z","status":400,"error":"Bad Request",
             "message":"Missing required header Idempotency-Key","fields":{"Idempotency-Key":"is required"}}""";

    public static final String OVER_CAPACITY = """
            {"timestamp":"2026-12-17T12:00:00Z","status":400,"error":"Bad Request",
             "message":"Too many guests for cabin Riverside","fields":{"guests":"Riverside sleeps at most 4"}}""";

    public static final String MALFORMED = """
            {"timestamp":"2026-12-17T12:00:00Z","status":400,"error":"Bad Request",
             "message":"Malformed request body","fields":{"checkIn":"has an invalid value"}}""";

    public static final String CABIN_NOT_FOUND = """
            {"timestamp":"2026-12-17T12:00:00Z","status":404,"error":"Not Found",
             "message":"Cabin 99 not found","fields":{}}""";

    public static final String BOOKING_NOT_FOUND = """
            {"timestamp":"2026-12-17T12:00:00Z","status":404,"error":"Not Found",
             "message":"Booking 99 not found","fields":{}}""";

    public static final String DATES_TAKEN = """
            {"timestamp":"2026-12-17T12:00:00Z","status":409,"error":"Conflict",
             "message":"Cabin 2 is already booked for some of the nights 2027-01-08 to 2027-01-11","fields":{}}""";

    public static final String KEY_REUSED = """
            {"timestamp":"2026-12-17T12:00:00Z","status":409,"error":"Conflict",
             "message":"Idempotency-Key was already used for a different booking request","fields":{}}""";
}
