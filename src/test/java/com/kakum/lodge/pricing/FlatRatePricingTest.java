package com.kakum.lodge.pricing;

import com.kakum.lodge.model.Cabin;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class FlatRatePricingTest {

    private final FlatRatePricing pricing = new FlatRatePricing();
    private final Cabin canopy = new Cabin(1L, "Canopy", 2, new BigDecimal("650.00"));

    @Test
    void pricesEachNightOfTheHalfOpenRange() {
        Quote quote = pricing.quote(canopy, LocalDate.of(2030, 1, 30), LocalDate.of(2030, 2, 2));

        assertThat(quote.numberOfNights()).isEqualTo(3);
        assertThat(quote.nights()).extracting(NightlyRate::night)
                .containsExactly(LocalDate.of(2030, 1, 30), LocalDate.of(2030, 1, 31), LocalDate.of(2030, 2, 1));
        assertThat(quote.total()).isEqualByComparingTo("1950.00");
    }

    @Test
    void aSingleNightCostsOneNightlyRate() {
        Quote quote = pricing.quote(canopy, LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2));

        assertThat(quote.numberOfNights()).isEqualTo(1);
        assertThat(quote.total()).isEqualByComparingTo("650.00");
    }
}
