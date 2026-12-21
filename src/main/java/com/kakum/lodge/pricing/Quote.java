package com.kakum.lodge.pricing;

import java.math.BigDecimal;
import java.util.List;

/**
 * The price of a stay, night by night. Immutable: once a booking is created its quote is
 * fixed, so a later rate change (e.g. seasonal pricing) never alters an existing booking.
 */
public record Quote(List<NightlyRate> nights, BigDecimal total) {

    public Quote {
        nights = List.copyOf(nights);
    }

    public static Quote of(List<NightlyRate> nights) {
        BigDecimal total = nights.stream().map(NightlyRate::rate).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Quote(nights, total);
    }

    public int numberOfNights() { return nights.size(); }
}
