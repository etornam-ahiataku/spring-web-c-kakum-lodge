package com.kakum.lodge.pricing;

import com.kakum.lodge.model.Cabin;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Today's pricing: every night costs the cabin's nightly rate. */
@Component
public class FlatRatePricing implements PricingPolicy {

    @Override
    public Quote quote(Cabin cabin, LocalDate checkIn, LocalDate checkOut) {
        return Quote.of(checkIn.datesUntil(checkOut)
                .map(night -> new NightlyRate(night, cabin.getNightlyRate()))
                .toList());
    }
}
