package com.kakum.lodge.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI lodgeOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Kakum Lodge Cabins API")
                .version("1.1.0")
                .description("""
                        Cabins and bookings for Kakum Lodge's front desk, plus retry-safe booking for guests' apps.

                        **Errors** always use one shape, `ApiError`: `{timestamp, status, error, message, fields}`.
                        `fields` maps a field (or header) name to what is wrong with it for 400 responses.

                        **Retry safety**: `POST /api/cabins/{cabinId}/bookings` requires an `Idempotency-Key` header.
                        Retrying with the same key and body returns the original 201 and never creates a second booking."""));
    }
}
