package com.kakum.lodge.pricing;

import com.kakum.lodge.model.Cabin;

import java.time.LocalDate;

/**
 * How a stay is priced. This is the extension point for the coming seasonal pricing:
 * a {@code SeasonalPricing} implementation replaces {@link FlatRatePricing} without any
 * change to the booking service, controller or API contract.
 *
 * <p>Implementations price each night of the half-open range {@code [checkIn, checkOut)}.
 */
public interface PricingPolicy {
    Quote quote(Cabin cabin, LocalDate checkIn, LocalDate checkOut);
}
