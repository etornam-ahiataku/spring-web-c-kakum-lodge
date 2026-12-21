package com.kakum.lodge;

import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.pricing.NightlyRate;
import com.kakum.lodge.pricing.PricingPolicy;
import com.kakum.lodge.pricing.Quote;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Evidence for DESIGN.md §10: seasonal pricing is a new {@link PricingPolicy} and nothing else.
 * This test only adds a bean. No service, controller, DTO or URI is changed or replaced, yet
 * bookings are priced by season night by night, and a rate change never alters an existing
 * booking or its replay.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(SeasonalPricingReadinessTest.SeasonalPricingConfig.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SeasonalPricingReadinessTest {

    /** A night falls in a season if from <= night <= to; its rate is the cabin's base rate times the multiplier. */
    record Season(LocalDate from, LocalDate to, BigDecimal multiplier) {
        boolean contains(LocalDate night) { return !night.isBefore(from) && !night.isAfter(to); }
    }

    /** The shape the real SeasonalPricing would take. Seasons are adjustable so a test can change rates. */
    static class SeasonalPricing implements PricingPolicy {
        final List<Season> seasons = new CopyOnWriteArrayList<>();

        @Override
        public Quote quote(Cabin cabin, LocalDate checkIn, LocalDate checkOut) {
            return Quote.of(checkIn.datesUntil(checkOut).map(night -> new NightlyRate(night, rateFor(cabin, night))).toList());
        }

        private BigDecimal rateFor(Cabin cabin, LocalDate night) {
            BigDecimal multiplier = seasons.stream().filter(s -> s.contains(night))
                    .map(Season::multiplier).findFirst().orElse(BigDecimal.ONE);
            return cabin.getNightlyRate().multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** The whole "deployment" of seasonal pricing: one @Primary bean. */
    @TestConfiguration
    static class SeasonalPricingConfig {
        @Bean
        @Primary
        SeasonalPricing seasonalPricing() { return new SeasonalPricing(); }
    }

    private static final Season HIGH_SEASON =
            new Season(LocalDate.of(2030, 12, 15), LocalDate.of(2031, 1, 5), new BigDecimal("1.5"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SeasonalPricing pricing;

    private ResultActions book(long cabinId, String key, String checkIn, String checkOut) throws Exception {
        return mockMvc.perform(post("/api/cabins/{cabinId}/bookings", cabinId).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"checkIn":"%s","checkOut":"%s","guests":2,"guestName":"Abena Ofori","phone":"0245556667"}
                        """.formatted(checkIn, checkOut)));
    }

    @Test
    void aStayCrossingIntoHighSeasonIsPricedNightByNight() throws Exception {
        pricing.seasons.add(HIGH_SEASON);

        // Riverside, base 900.00. Nights 13 and 14 Dec are low season; 15 and 16 Dec are high season (x1.5).
        book(2, UUID.randomUUID().toString(), "2030-12-13", "2030-12-17")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priceBreakdown[0].rate").value(900.00))
                .andExpect(jsonPath("$.priceBreakdown[1].rate").value(900.00))
                .andExpect(jsonPath("$.priceBreakdown[2].rate").value(1350.00))
                .andExpect(jsonPath("$.priceBreakdown[3].rate").value(1350.00))
                .andExpect(jsonPath("$.totalPrice").value(4500.00));
    }

    @Test
    void aRateChangeNeverAltersAnExistingBookingOrItsReplay() throws Exception {
        String key = UUID.randomUUID().toString();
        book(2, key, "2030-12-13", "2030-12-17")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(3600.00)); // no season yet: 4 x 900

        pricing.seasons.add(HIGH_SEASON); // rates change after the booking was made

        book(2, key, "2030-12-13", "2030-12-17") // the guest's app retries
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.totalPrice").value(3600.00)); // the price the guest agreed to
        mockMvc.perform(get("/api/bookings/3/history"))
                .andExpect(jsonPath("$[0].totalPrice").value(3600.00));

        book(3, UUID.randomUUID().toString(), "2030-12-20", "2030-12-23") // a new booking gets the new rates
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(5400.00)); // Forest Family: 3 nights x 1200 x 1.5
    }
}
