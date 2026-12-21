package com.kakum.lodge;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Keeps the OpenAPI description honest: it must list the status codes the code really returns,
 * with the shared ApiError schema for errors. Also writes target/openapi.json for inspection.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractTest {

    private static final String API_ERROR = "#/components/schemas/ApiError";

    @Autowired
    private MockMvc mockMvc;

    private DocumentContext spec;

    @BeforeEach
    void loadSpec() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/openapi.json"), json);
        spec = JsonPath.parse(json);
    }

    private Map<String, Object> responses(String path, String verb) {
        return spec.read("$.paths['" + path + "']." + verb + ".responses");
    }

    @Test
    void guestBookingDocumentsEveryOutcome() {
        assertThat(responses("/api/cabins/{cabinId}/bookings", "post")).containsOnlyKeys("201", "400", "404", "409");
        for (String code : List.of("400", "404", "409")) {
            String ref = spec.read("$.paths['/api/cabins/{cabinId}/bookings'].post.responses['" + code + "'].content['application/json'].schema['$ref']");
            assertThat(ref).as("error schema for %s", code).isEqualTo(API_ERROR);
        }
    }

    @Test
    void guestBookingDocumentsTheIdempotencyKeyAndResponseHeaders() {
        List<Map<String, Object>> header = spec.read(
                "$.paths['/api/cabins/{cabinId}/bookings'].post.parameters[?(@.name == 'Idempotency-Key')]");
        assertThat(header).singleElement().satisfies(p -> {
            assertThat(p).containsEntry("in", "header").containsEntry("required", true);
        });
        Map<String, Object> headers = spec.read("$.paths['/api/cabins/{cabinId}/bookings'].post.responses['201'].headers");
        assertThat(headers).containsKeys("Location", "Idempotency-Key", "Idempotent-Replayed");
    }

    @Test
    void theBookingCollectionIsReadable() {
        assertThat(responses("/api/cabins/{cabinId}/bookings", "get")).containsOnlyKeys("200", "400", "404");
    }

    @Test
    void availabilityDocumentsItsQueryParametersAndErrors() {
        assertThat(responses("/api/cabins/{cabinId}/availability", "get")).containsOnlyKeys("200", "400", "404");
        List<String> params = spec.read("$.paths['/api/cabins/{cabinId}/availability'].get.parameters[*].name");
        assertThat(params).contains("cabinId", "checkIn", "checkOut", "guests");
    }

    @Test
    void historyDocuments404() {
        assertThat(responses("/api/bookings/{id}/history", "get")).containsKeys("200", "404");
    }

    @Test
    void existingEndpointsDocumentTheirRealSuccessCodes() {
        assertThat(responses("/api/cabins", "post")).containsKey("201").doesNotContainKey("200");
        assertThat(responses("/api/bookings", "post")).containsKeys("201", "400", "404").doesNotContainKey("200");
        assertThat(responses("/api/cabins/{id}", "delete")).containsKey("204").doesNotContainKey("200");
        assertThat(responses("/api/bookings/{id}", "delete")).containsKey("204").doesNotContainKey("200");
    }

    @Test
    void everyDocumentedBodyIsJson() {
        List<Map<String, Object>> contents = spec.read("$.paths.*.*.responses.*.content");
        List<String> mediaTypes = contents.stream().flatMap(c -> c.keySet().stream()).toList();
        assertThat(mediaTypes).isNotEmpty().containsOnly("application/json");
    }

    @Test
    void apiErrorSchemaHasTheSharedShape() {
        Map<String, Object> props = spec.read("$.components.schemas.ApiError.properties");
        assertThat(props).containsOnlyKeys("timestamp", "status", "error", "message", "fields");
    }
}
