package com.kakum.lodge.repository;

import com.kakum.lodge.model.BookingEvent;
import com.kakum.lodge.model.BookingEventType;
import com.kakum.lodge.model.BookingSource;
import com.kakum.lodge.model.Booking;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Append-only store of booking events. There is deliberately no update or delete method:
 * history is never lost, even when the booking itself is changed or cancelled.
 */
@Repository
public class BookingHistoryRepository {

    private final Map<Long, List<BookingEvent>> eventsByBooking = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public BookingEvent append(BookingEventType type, BookingSource source, Instant at,
                               Booking snapshot, BigDecimal totalPrice) {
        BookingEvent event = new BookingEvent(sequence.incrementAndGet(), type, source, at, snapshot, totalPrice);
        eventsByBooking.computeIfAbsent(snapshot.getId(), id -> new CopyOnWriteArrayList<>()).add(event);
        return event;
    }

    /** Events for one booking, oldest first. Empty if the booking has no recorded history. */
    public List<BookingEvent> findByBookingId(Long bookingId) {
        return List.copyOf(eventsByBooking.getOrDefault(bookingId, List.of()));
    }
}
