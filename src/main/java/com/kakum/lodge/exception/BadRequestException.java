package com.kakum.lodge.exception;

import java.util.Map;

public class BadRequestException extends RuntimeException {

    private final Map<String, String> fields;

    public BadRequestException(String message) { this(message, Map.of()); }

    /** A business-rule 400 that can point at the offending field(s), e.g. guests over capacity. */
    public BadRequestException(String message, Map<String, String> fields) {
        super(message);
        this.fields = Map.copyOf(fields);
    }

    public Map<String, String> getFields() { return fields; }
}
