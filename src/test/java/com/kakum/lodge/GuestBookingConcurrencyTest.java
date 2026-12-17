package com.kakum.lodge;

import com.kakum.lodge.dto.GuestBookingRequest;
import com.kakum.lodge.exception.ConflictException;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.service.BookingOutcome;
import com.kakum.lodge.service.GuestBookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retries can arrive at the same moment (the app times out and resends while the first
 * request is still running). Fires many requests at once at the service.
 */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class GuestBookingConcurrencyTest {

    private static final int THREADS = 16;
    private static final GuestBookingRequest REQUEST = new GuestBookingRequest(
            LocalDate.of(2030, 5, 1), LocalDate.of(2030, 5, 4), 2, "Kofi Mensah", "0241112223");

    @Autowired
    private GuestBookingService service;

    @Autowired
    private BookingRepository bookings;

    @Test
    void simultaneousRetriesWithTheSameKeyCreateExactlyOneBooking() throws Exception {
        String key = UUID.randomUUID().toString();

        List<BookingOutcome> outcomes = runAtOnce(() -> service.book(1L, key, REQUEST));

        assertThat(outcomes).extracting(o -> o.booking().id()).containsOnly(outcomes.get(0).booking().id());
        assertThat(outcomes).filteredOn(o -> !o.replayed()).hasSize(1);
        assertThat(bookings.findByCabinId(1L)).hasSize(2); // 1 seeded + exactly 1 new
    }

    @Test
    void simultaneousRequestsWithDifferentKeysForTheSameDatesBookOnlyOnce() throws Exception {
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> {
                try {
                    return service.book(1L, UUID.randomUUID().toString(), REQUEST);
                } catch (ConflictException e) {
                    return e;
                }
            });
        }

        List<Object> results = runAll(tasks);

        assertThat(results).filteredOn(r -> r instanceof BookingOutcome).hasSize(1);
        assertThat(results).filteredOn(r -> r instanceof ConflictException).hasSize(THREADS - 1);
        assertThat(bookings.findByCabinId(1L)).hasSize(2);
    }

    private List<BookingOutcome> runAtOnce(Callable<BookingOutcome> task) throws Exception {
        List<Callable<BookingOutcome>> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(task);
        }
        return runAll(tasks);
    }

    /** Releases all tasks together through a latch so they genuinely race. */
    private static <T> List<T> runAll(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures) {
                results.add(f.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
