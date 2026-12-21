package com.kakum.lodge;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /api/cabins/{cabinId}/bookings: happy path, every error path, and retry safety.
 * Dates are far in the future so @FutureOrPresent never makes these tests expire.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class GuestBookingApiTest {

    private static final String KEY = "Idempotency-Key";

    /** Riverside (cabin 2) sleeps 4 at 900.00 a night. Seeded: 2 bookings, none in 2030. */
    private static final String BODY = """
            {"checkIn":"2030-01-08","checkOut":"2030-01-11","guests":3,
             "guestName":"Nana Asante","phone":"0277001122"}
            """;

    @Autowired
    private MockMvc mockMvc;

    private static String newKey() { return UUID.randomUUID().toString(); }

    private ResultActions book(long cabinId, String key, String body) throws Exception {
        var request = post("/api/cabins/{cabinId}/bookings", cabinId)
                .contentType(MediaType.APPLICATION_JSON).content(body);
        if (key != null) {
            request.header(KEY, key);
        }
        return mockMvc.perform(request);
    }

    private int bookingCount() throws Exception {
        String json = mockMvc.perform(get("/api/bookings")).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.length()");
    }

    // ---------- happy path ----------

    @Test
    void booksACabinAndReturns201WithLocationAndPrice() throws Exception {
        book(2, newKey(), BODY)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/bookings/3")))
                .andExpect(header().string("Idempotent-Replayed", "false"))
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.cabinId").value(2))
                .andExpect(jsonPath("$.cabinName").value("Riverside"))
                .andExpect(jsonPath("$.nights").value(3))
                .andExpect(jsonPath("$.priceBreakdown.length()").value(3))
                .andExpect(jsonPath("$.priceBreakdown[0].night").value("2030-01-08"))
                .andExpect(jsonPath("$.totalPrice").value(2700.00))
                .andExpect(jsonPath("$.bookedAt").exists());
    }

    @Test
    void guestBookingIsVisibleToTheFrontDeskAtTheLocation() throws Exception {
        book(2, newKey(), BODY).andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.guestName").value("Nana Asante"))
                .andExpect(jsonPath("$.cabinId").value(2));
    }

    @Test
    void sameDayTurnoverIsNotAnOverlap() throws Exception {
        book(2, newKey(), BODY).andExpect(status().isCreated());

        book(2, newKey(), BODY.replace("2030-01-11", "2030-01-13").replace("2030-01-08", "2030-01-11"))
                .andExpect(status().isCreated());
    }

    // ---------- retry safety ----------

    @Test
    void retryWithTheSameKeyReplaysTheBookingAndCreatesNoDuplicate() throws Exception {
        String key = newKey();
        int before = bookingCount();

        book(2, key, BODY).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(header().string("Idempotent-Replayed", "false"));

        book(2, key, BODY).andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/bookings/3")))
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.totalPrice").value(2700.00));

        // Exactly one booking was created, and only one CREATED event recorded.
        assertThat(bookingCount()).isEqualTo(before + 1);
        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("CREATED"));
    }

    @Test
    void sameKeyWithADifferentBodyIsRefusedWith409() throws Exception {
        String key = newKey();
        book(2, key, BODY).andExpect(status().isCreated());
        int after = bookingCount();

        book(2, key, BODY.replace("\"guests\":3", "\"guests\":4"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(containsString("Idempotency-Key")));

        assertThat(bookingCount()).isEqualTo(after);
    }

    @Test
    void sameKeyForADifferentCabinIsRefusedWith409() throws Exception {
        String key = newKey();
        book(2, key, BODY).andExpect(status().isCreated());

        book(3, key, BODY).andExpect(status().isConflict());
    }

    @Test
    void newKeyForTheSameDatesIsStillNotADuplicate() throws Exception {
        book(2, newKey(), BODY).andExpect(status().isCreated());

        // A buggy client that makes a new key on retry hits the overlap rule instead.
        book(2, newKey(), BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already booked")));
    }

    @Test
    void aFailedAttemptIsNotRememberedSoItsRetryIsReEvaluated() throws Exception {
        book(2, newKey(), BODY).andExpect(status().isCreated()); // booking 3 holds the dates
        String key = newKey();

        book(2, key, BODY).andExpect(status().isConflict());     // refused, nothing recorded
        mockMvc.perform(delete("/api/bookings/3")).andExpect(status().isNoContent());

        book(2, key, BODY)                                         // same key, dates now free
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "false"));
    }

    @Test
    void retryAfterTheBookingWasCancelledReplaysButDoesNotRecreateIt() throws Exception {
        String key = newKey();
        book(2, key, BODY).andExpect(status().isCreated());
        mockMvc.perform(delete("/api/bookings/3")).andExpect(status().isNoContent());
        int afterCancel = bookingCount();

        book(2, key, BODY)
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(3));

        assertThat(bookingCount()).isEqualTo(afterCancel);
        mockMvc.perform(get("/api/bookings/3")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[1].type").value("CANCELLED"));
    }

    // ---------- 400 ----------

    @Test
    void missingIdempotencyKeyIs400WithFieldDetail() throws Exception {
        book(2, null, BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").value("is required"));
    }

    @Test
    void malformedIdempotencyKeyIs400() throws Exception {
        book(2, "short", BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").exists());
    }

    @Test
    void invalidBodyIs400WithFieldLevelDetail() throws Exception {
        book(2, newKey(), "{\"checkOut\":\"2030-01-11\",\"guests\":0,\"guestName\":\"\",\"phone\":\"abc\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid request"))
                .andExpect(jsonPath("$.fields.checkIn").exists())
                .andExpect(jsonPath("$.fields.guests").exists())
                .andExpect(jsonPath("$.fields.guestName").exists())
                .andExpect(jsonPath("$.fields.phone").exists());
    }

    @Test
    void checkOutNotAfterCheckInIs400OnTheCheckOutField() throws Exception {
        book(2, newKey(), BODY.replace("2030-01-11", "2030-01-08"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkOut").value("must be after checkIn"));
    }

    @Test
    void checkInInThePastIs400() throws Exception {
        book(2, newKey(), BODY.replace("2030-01-08", "2020-01-08"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkIn").exists());
    }

    @Test
    void moreGuestsThanTheCabinSleepsIs400OnTheGuestsField() throws Exception {
        book(2, newKey(), BODY.replace("\"guests\":3", "\"guests\":5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.guests").value("Riverside sleeps at most 4"));
    }

    @Test
    void malformedJsonIs400InTheSharedShape() throws Exception {
        book(2, newKey(), BODY.replace("\"2030-01-08\"", "\"next tuesday\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"))
                .andExpect(jsonPath("$.fields.checkIn").exists());
    }

    @Test
    void nonNumericCabinIdIs400() throws Exception {
        mockMvc.perform(post("/api/cabins/abc/bookings").header(KEY, newKey())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.cabinId").exists());
    }

    // ---------- the collection is readable ----------

    @Test
    void theCollectionPostedToListsTheCabinsBookingsIncludingTheNewOne() throws Exception {
        mockMvc.perform(get("/api/cabins/2/bookings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].guestName").value("Efua Sarpong"));

        book(2, newKey(), BODY).andExpect(status().isCreated());

        mockMvc.perform(get("/api/cabins/2/bookings"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].id").value(3))
                .andExpect(jsonPath("$[1].guestName").value("Nana Asante"));
    }

    @Test
    void listingAnUnknownCabinsBookingsIs404() throws Exception {
        mockMvc.perform(get("/api/cabins/99/bookings"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cabin 99 not found"));
    }

    // ---------- 404 ----------

    @Test
    void unknownCabinIs404() throws Exception {
        book(99, newKey(), BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cabin 99 not found"));
    }

    // ---------- 409 ----------

    @Test
    void overlappingAnotherGuestBookingIs409() throws Exception {
        book(2, newKey(), BODY).andExpect(status().isCreated());

        book(2, newKey(), BODY.replace("2030-01-08", "2030-01-10").replace("2030-01-11", "2030-01-14"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void overlappingAFrontDeskBookingIs409() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("""
                        {"cabinId":2,"checkIn":"2030-01-01","checkOut":"2030-01-20","guests":2,
                         "guestName":"Front Desk Guest","phone":"0200000000"}"""))
                .andExpect(status().isCreated());

        book(2, newKey(), BODY).andExpect(status().isConflict());
    }
}
