package com.kakum.lodge.repository;

import com.kakum.lodge.model.Booking;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Overlap rule on the half-open range [checkIn, checkOut). */
class BookingRepositoryOverlapTest {

    private BookingRepository repository;

    @BeforeEach
    void existingStayOn10thTo15th() {
        repository = new BookingRepository(); // seeds: cabin 2 Dec 20-23 2026, cabin 1 Dec 27-29 2026
        repository.save(new Booking(null, 3L, LocalDate.of(2030, 6, 10), LocalDate.of(2030, 6, 15), 2, "A", "0200000000"));
    }

    @ParameterizedTest(name = "{0} to {1} overlaps: {2}")
    @CsvSource({
            "2030-06-05, 2030-06-10, false", // ends the day the existing stay starts
            "2030-06-15, 2030-06-18, false", // starts the day the existing stay ends
            "2030-06-01, 2030-06-05, false", // entirely before
            "2030-06-09, 2030-06-11, true",  // overlaps the first night
            "2030-06-14, 2030-06-16, true",  // overlaps the last night
            "2030-06-11, 2030-06-12, true",  // inside
            "2030-06-01, 2030-06-30, true",  // encloses
            "2030-06-10, 2030-06-15, true",  // identical
    })
    void detectsOverlapsOnTheSameCabin(LocalDate checkIn, LocalDate checkOut, boolean overlaps) {
        assertThat(repository.findOverlapping(3L, checkIn, checkOut).isEmpty()).isEqualTo(!overlaps);
    }

    @Test
    void ignoresOtherCabins() {
        assertThat(repository.findOverlapping(1L, LocalDate.of(2030, 6, 10), LocalDate.of(2030, 6, 15))).isEmpty();
    }
}
