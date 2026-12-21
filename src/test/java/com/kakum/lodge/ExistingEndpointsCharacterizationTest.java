package com.kakum.lodge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pins down behaviour of the existing endpoints that the shipped tests do not cover,
 * but that the guest-booking work sits next to. Written before the change so that
 * any drift in status code is caught.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ExistingEndpointsCharacterizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void malformedJsonOnExistingBookingCreateIsStill400() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformedJsonOnExistingCabinUpdateIsStill400() throws Exception {
        mockMvc.perform(put("/api/cabins/1").contentType(MediaType.APPLICATION_JSON).content("{\"sleeps\":\"many\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformedJsonNowUsesTheSharedErrorShape() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Malformed request body"))
                .andExpect(jsonPath("$.fields").isMap());
    }

    @Test
    void nonNumericIdOnExistingEndpointIsStill400() throws Exception {
        mockMvc.perform(get("/api/cabins/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.id").exists());
    }

    @Test
    void frontDeskCanStillBookOverlappingDatesAsBefore() throws Exception {
        // The front desk endpoint has never checked overlaps; it must keep accepting this.
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("""
                        {"cabinId":2,"checkIn":"2026-12-21","checkOut":"2026-12-22","guests":1,
                         "guestName":"Overlap Test","phone":"0200000000"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cabinId").value(2));
    }
}
