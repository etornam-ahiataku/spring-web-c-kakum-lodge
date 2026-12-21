package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingEventResponse;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingEvent;
import com.kakum.lodge.model.BookingEventType;
import com.kakum.lodge.model.BookingSource;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Records and reads the append-only history that lets a disputed stay be reconstructed. */
@Service
public class BookingHistoryService {

    private final BookingHistoryRepository history;
    private final BookingRepository bookings;
    private final Clock clock;

    public BookingHistoryService(BookingHistoryRepository history, BookingRepository bookings, Clock clock) {
        this.history = history;
        this.bookings = bookings;
        this.clock = clock;
    }

    public BookingEvent record(BookingEventType type, BookingSource source, Booking snapshot, BigDecimal totalPrice) {
        return record(type, source, snapshot, totalPrice, clock.instant());
    }

    /** Records with a caller-supplied time, so one change has one timestamp everywhere it is stored. */
    public BookingEvent record(BookingEventType type, BookingSource source, Booking snapshot, BigDecimal totalPrice,
                               Instant at) {
        return history.append(type, source, at, snapshot, totalPrice);
    }

    /**
     * The history of a booking, oldest first. Still available after the booking is cancelled.
     * 404 only if no booking has ever had this id.
     */
    public List<BookingEventResponse> historyOf(Long bookingId) {
        List<BookingEvent> events = history.findByBookingId(bookingId);
        if (events.isEmpty() && !bookings.existsById(bookingId)) {
            throw new NotFoundException("Booking " + bookingId + " not found");
        }
        return events.stream().map(BookingHistoryService::toResponse).toList();
    }

    static BookingEventResponse toResponse(BookingEvent e) {
        Booking b = e.snapshot();
        return new BookingEventResponse(e.sequence(), e.type(), e.source(), e.occurredAt(),
                b.getId(), b.getCabinId(), b.getCheckIn(), b.getCheckOut(),
                b.getGuests(), b.getGuestName(), b.getPhone(), e.totalPrice());
    }
}
