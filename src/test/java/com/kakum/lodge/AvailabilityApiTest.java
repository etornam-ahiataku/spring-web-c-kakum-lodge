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
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/cabins/{cabinId}/availability: the improvement beyond the brief. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AvailabilityApiTest {

    @Autowired
    private MockMvc mockMvc;

    private ResultActions check(long cabinId, String checkIn, String checkOut, String guests) throws Exception {
        var request = get("/api/cabins/{cabinId}/availability", cabinId).param("checkIn", checkIn).param("checkOut", checkOut);
        if (guests != null) {
            request.param("guests", guests);
        }
        return mockMvc.perform(request);
    }

    private ResultActions bookGuest(long cabinId, String checkIn, String checkOut, int guests) throws Exception {
        return mockMvc.perform(post("/api/cabins/{cabinId}/bookings", cabinId)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"checkIn":"%s","checkOut":"%s","guests":%d,"guestName":"Esi Quaye","phone":"0551234567"}
                        """.formatted(checkIn, checkOut, guests)));
    }

    @Test
    void freeDatesAreAvailableWithAPriceQuote() throws Exception {
        check(2, "2030-01-08", "2030-01-11", "3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.reasons.length()").value(0))
                .andExpect(jsonPath("$.cabinName").value("Riverside"))
                .andExpect(jsonPath("$.sleeps").value(4))
                .andExpect(jsonPath("$.nights").value(3))
                .andExpect(jsonPath("$.totalPrice").value(2700.00));
    }

    @Test
    void takenDatesAreUnavailableAndListExactlyTheTakenNights() throws Exception {
        bookGuest(2, "2030-01-09", "2030-01-11", 2).andExpect(status().isCreated());

        check(2, "2030-01-08", "2030-01-12", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reasons[0]").value("DATES_TAKEN"))
                .andExpect(jsonPath("$.unavailableNights.length()").value(2))
                .andExpect(jsonPath("$.unavailableNights[0]").value("2030-01-09"))
                .andExpect(jsonPath("$.unavailableNights[1]").value("2030-01-10"));
    }

    @Test
    void tooManyGuestsIsUnavailableWithTheReason() throws Exception {
        check(1, "2030-01-08", "2030-01-11", "3")
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reasons[0]").value("OVER_CAPACITY"));
    }

    @Test
    void sameDayTurnoverIsAvailable() throws Exception {
        bookGuest(2, "2030-01-05", "2030-01-08", 2).andExpect(status().isCreated());

        check(2, "2030-01-08", "2030-01-11", "2").andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void theQuoteIsThePriceTheBookingCharges() throws Exception {
        String quote = check(3, "2030-04-01", "2030-04-05", "4").andReturn().getResponse().getContentAsString();
        String booked = bookGuest(3, "2030-04-01", "2030-04-05", 4).andReturn().getResponse().getContentAsString();

        Object quoted = JsonPath.read(quote, "$.totalPrice");
        Object charged = JsonPath.read(booked, "$.totalPrice");
        assertThat(quoted).isEqualTo(charged);
    }

    @Test
    void anAvailableAnswerMeansTheBookingSucceedsAndAnUnavailableOneMeansItIsRefused() throws Exception {
        check(2, "2030-07-01", "2030-07-03", "2").andExpect(jsonPath("$.available").value(true));
        bookGuest(2, "2030-07-01", "2030-07-03", 2).andExpect(status().isCreated());

        check(2, "2030-07-01", "2030-07-03", "2").andExpect(jsonPath("$.available").value(false));
        bookGuest(2, "2030-07-01", "2030-07-03", 2).andExpect(status().isConflict());
    }

    @Test
    void checkingCreatesNothingAndRevealsNoOtherGuestDetails() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("""
                        {"cabinId":2,"checkIn":"2030-01-09","checkOut":"2030-01-10","guests":2,
                         "guestName":"Private Person","phone":"0209999999"}"""))
                .andExpect(status().isCreated());

        check(2, "2030-01-08", "2030-01-11", "2")
                .andExpect(content().string(not(containsString("Private Person"))))
                .andExpect(content().string(not(containsString("0209999999"))));
        mockMvc.perform(get("/api/bookings")).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void unknownCabinIs404() throws Exception {
        check(99, "2030-01-08", "2030-01-11", null).andExpect(status().isNotFound());
    }

    @Test
    void missingCheckInIs400WithFieldDetail() throws Exception {
        mockMvc.perform(get("/api/cabins/2/availability").param("checkOut", "2030-01-11"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkIn").exists());
    }

    @Test
    void checkOutNotAfterCheckInIs400() throws Exception {
        check(2, "2030-01-11", "2030-01-11", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkOut").value("must be after checkIn"));
    }

    @Test
    void unparseableDateIs400WithFieldDetail() throws Exception {
        check(2, "tomorrow", "2030-01-11", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.checkIn").value("has an invalid value"));
    }
}
