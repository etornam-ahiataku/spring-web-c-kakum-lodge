package com.kakum.lodge.repository;

import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.IdempotencyRecord;
import com.kakum.lodge.pricing.Quote;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdempotencyRepositoryTest {

    private final IdempotencyRepository repository = new IdempotencyRepository();

    private static IdempotencyRecord record(String key, long bookingId) {
        Booking booking = new Booking(bookingId, 1L, LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2), 1, "A", "0200000000");
        return new IdempotencyRecord(key, "fingerprint", booking, "Canopy", Quote.of(List.of()), Instant.EPOCH);
    }

    @Test
    void storesAndFindsARecordByKey() {
        repository.insert(record("key-00000001", 3L));

        assertThat(repository.findByKey("key-00000001")).get()
                .satisfies(r -> assertThat(r.booking().getId()).isEqualTo(3L));
        assertThat(repository.findByKey("key-unknown")).isEmpty();
    }

    @Test
    void storingTheSameKeyTwiceFailsLoudlyAndKeepsTheFirstRecord() {
        repository.insert(record("key-00000001", 3L));

        assertThatThrownBy(() -> repository.insert(record("key-00000001", 4L)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(repository.findByKey("key-00000001").orElseThrow().booking().getId()).isEqualTo(3L);
    }
}
