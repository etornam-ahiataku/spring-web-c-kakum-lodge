package com.kakum.lodge;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/bookings/{id}/history: a disputed stay can always be reconstructed. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookingHistoryApiTest {

    private static final String FRONT_DESK_BODY = """
            {"cabinId":3,"checkIn":"2030-02-01","checkOut":"2030-02-04","guests":5,
             "guestName":"Ama Mensah","phone":"0244000111"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void frontDeskCreateUpdateAndCancelAreAllKeptAfterTheBookingIsGone() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(FRONT_DESK_BODY))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/api/bookings/3").contentType(MediaType.APPLICATION_JSON)
                        .content(FRONT_DESK_BODY.replace("\"guests\":5", "\"guests\":6")))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/bookings/3")).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/bookings/3")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[0].guests").value(5))
                .andExpect(jsonPath("$[1].type").value("UPDATED"))
                .andExpect(jsonPath("$[1].guests").value(6))
                .andExpect(jsonPath("$[2].type").value("CANCELLED"))
                .andExpect(jsonPath("$[2].source").value("FRONT_DESK"));
    }

    @Test
    void guestBookingHistoryRecordsTheSourceAndThePriceAtBookingTime() throws Exception {
        mockMvc.perform(post("/api/cabins/1/bookings").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"checkIn":"2030-03-01","checkOut":"2030-03-03","guests":2,
                                 "guestName":"Yaw Boateng","phone":"0209998887"}"""))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(jsonPath("$[0].source").value("GUEST_APP"))
                .andExpect(jsonPath("$[0].totalPrice").value(1300.00));
    }

    @Test
    void guestBookingHasOneTimestampInTheResponseAndTheHistory() throws Exception {
        String booked = mockMvc.perform(post("/api/cabins/1/bookings").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"checkIn":"2030-03-01","checkOut":"2030-03-03","guests":2,
                                 "guestName":"Yaw Boateng","phone":"0209998887"}"""))
                .andReturn().getResponse().getContentAsString();
        String history = mockMvc.perform(get("/api/bookings/3/history")).andReturn().getResponse().getContentAsString();

        String bookedAt = JsonPath.read(booked, "$.bookedAt");
        String occurredAt = JsonPath.read(history, "$[0].occurredAt");
        assertThat(occurredAt).isEqualTo(bookedAt);
    }

    @Test
    void bookingThatExistedBeforeHistoryHasAnEmptyHistory() throws Exception {
        mockMvc.perform(get("/api/bookings/1/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void historyOfABookingThatNeverExistedIs404() throws Exception {
        mockMvc.perform(get("/api/bookings/99/history"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Booking 99 not found"));
    }
}
