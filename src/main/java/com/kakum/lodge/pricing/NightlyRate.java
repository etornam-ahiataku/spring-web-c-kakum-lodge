package com.kakum.lodge.pricing;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The price of one night of a stay. */
public record NightlyRate(LocalDate night, BigDecimal rate) {
}
