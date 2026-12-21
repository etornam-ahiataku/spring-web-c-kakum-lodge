package com.kakum.lodge.validation;

import java.time.LocalDate;

/** Implemented by any request that carries a stay's date range. */
public interface StayDates {
    LocalDate checkIn();
    LocalDate checkOut();
}
