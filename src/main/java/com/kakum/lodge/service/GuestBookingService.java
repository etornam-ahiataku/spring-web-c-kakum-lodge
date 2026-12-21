package com.kakum.lodge.service;

import com.kakum.lodge.dto.AvailabilityQuery;
import com.kakum.lodge.dto.AvailabilityResponse;
import com.kakum.lodge.dto.AvailabilityResponse.UnavailableReason;
import com.kakum.lodge.dto.BookingResponse;
import com.kakum.lodge.dto.GuestBookingRequest;
import com.kakum.lodge.dto.GuestBookingResponse;
import com.kakum.lodge.dto.NightlyRateResponse;
import com.kakum.lodge.exception.BadRequestException;
import com.kakum.lodge.exception.ConflictException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingEventType;
import com.kakum.lodge.model.BookingSource;
import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.model.IdempotencyRecord;
import com.kakum.lodge.pricing.PricingPolicy;
import com.kakum.lodge.pricing.Quote;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import com.kakum.lodge.repository.IdempotencyRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;

/**
 * A guest books a cabin. All business rules live here: retry safety (Idempotency-Key),
 * capacity, overlap detection, pricing and history.
 */
@Service
public class GuestBookingService {

    public static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final Pattern KEY_FORMAT = Pattern.compile("^[A-Za-z0-9_-]{8,64}$");

    private final BookingRepository bookings;
    private final CabinRepository cabins;
    private final IdempotencyRepository idempotency;
    private final BookingHistoryService history;
    private final PricingPolicy pricing;
    private final Clock clock;

    /*
     * One lock around "check key -> check overlap -> save -> remember key". Without it, two
     * identical requests arriving together could both pass the checks and both save.
     * One lock is enough for one lodge on one server. With several servers this becomes a
     * unique constraint on the key plus a transactional overlap check in the database.
     */
    private final ReentrantLock bookingLock = new ReentrantLock();

    public GuestBookingService(BookingRepository bookings, CabinRepository cabins, IdempotencyRepository idempotency,
                               BookingHistoryService history, PricingPolicy pricing, Clock clock) {
        this.bookings = bookings;
        this.cabins = cabins;
        this.idempotency = idempotency;
        this.history = history;
        this.pricing = pricing;
        this.clock = clock;
    }

    public BookingOutcome book(Long cabinId, String idempotencyKey, GuestBookingRequest request) {
        requireValidKey(idempotencyKey);
        String fingerprint = fingerprint(cabinId, request);

        bookingLock.lock();
        try {
            // 1. Seen this key before? Replay the original answer; never decide twice.
            Optional<IdempotencyRecord> previous = idempotency.findByKey(idempotencyKey);
            if (previous.isPresent()) {
                if (!previous.get().fingerprint().equals(fingerprint)) {
                    throw new ConflictException(IDEMPOTENCY_HEADER + " was already used for a different booking request");
                }
                return new BookingOutcome(toResponse(previous.get()), true);
            }

            // 2. Business rules. A failure here records nothing, so a retry is re-evaluated.
            Cabin cabin = cabins.findById(cabinId)
                    .orElseThrow(() -> new NotFoundException("Cabin " + cabinId + " not found"));
            checkRequest(cabin, request);

            // 3. Create, price, record history, remember the key.
            Quote quote = pricing.quote(cabin, request.checkIn(), request.checkOut());
            Booking saved = bookings.save(new Booking(null, cabinId, request.checkIn(), request.checkOut(),
                    request.guests(), request.guestName(), request.phone()));
            Instant bookedAt = clock.instant(); // one moment: the response's bookedAt equals the history event's time
            history.record(BookingEventType.CREATED, BookingSource.GUEST_APP, saved, quote.total(), bookedAt);
            IdempotencyRecord record = idempotency.insert(new IdempotencyRecord(
                    idempotencyKey, fingerprint, saved, cabin.getName(), quote, bookedAt));
            return new BookingOutcome(toResponse(record), false);
        } finally {
            bookingLock.unlock();
        }
    }

    /**
     * The bookings of one cabin (guest and front desk), oldest first, in the same representation as
     * GET /api/bookings/{id}. Unlike GET /api/bookings?cabinId=, an unknown cabin is a 404 because the
     * cabin is part of the resource's URI.
     */
    public List<BookingResponse> bookingsOf(Long cabinId) {
        if (!cabins.existsById(cabinId)) {
            throw new NotFoundException("Cabin " + cabinId + " not found");
        }
        return bookings.findByCabinId(cabinId).stream().map(BookingService::toResponse).toList();
    }

    private void checkRequest(Cabin cabin, GuestBookingRequest r) {
        if (!r.checkOut().isAfter(r.checkIn())) { // also enforced by @ValidStayDates; kept for non-HTTP callers
            throw new BadRequestException("Invalid request", Map.of("checkOut", "must be after checkIn"));
        }
        if (exceedsCapacity(cabin, r.guests())) {
            throw new BadRequestException("Too many guests for cabin " + cabin.getName(),
                    Map.of("guests", cabin.getName() + " sleeps at most " + cabin.getSleeps()));
        }
        if (!takenNights(cabin.getId(), r.checkIn(), r.checkOut()).isEmpty()) {
            throw new ConflictException("Cabin " + cabin.getId() + " is already booked for some of the nights "
                    + r.checkIn() + " to " + r.checkOut());
        }
    }

    /**
     * Answers "could I book this, and what would it cost?" without booking anything. It uses the
     * same rules and the same PricingPolicy as {@link #book}, so the quote is the price charged.
     * It is a snapshot, not a hold: someone else can still book the dates before the guest does.
     */
    public AvailabilityResponse checkAvailability(Long cabinId, AvailabilityQuery q) {
        Cabin cabin = cabins.findById(cabinId)
                .orElseThrow(() -> new NotFoundException("Cabin " + cabinId + " not found"));
        List<LocalDate> taken = takenNights(cabinId, q.checkIn(), q.checkOut());
        List<UnavailableReason> reasons = new ArrayList<>();
        if (!taken.isEmpty()) {
            reasons.add(UnavailableReason.DATES_TAKEN);
        }
        if (q.guests() != null && exceedsCapacity(cabin, q.guests())) {
            reasons.add(UnavailableReason.OVER_CAPACITY);
        }
        Quote quote = pricing.quote(cabin, q.checkIn(), q.checkOut());
        return new AvailabilityResponse(cabinId, cabin.getName(), cabin.getSleeps(), q.checkIn(), q.checkOut(),
                q.guests(), reasons.isEmpty(), reasons, taken, quote.numberOfNights(), toRates(quote), quote.total());
    }

    // ---- rules shared by book() and checkAvailability(), so they can never disagree ----

    private static boolean exceedsCapacity(Cabin cabin, int guests) { return guests > cabin.getSleeps(); }

    /** Nights in [checkIn, checkOut) already held by another booking of this cabin. No guest details. */
    private List<LocalDate> takenNights(Long cabinId, LocalDate checkIn, LocalDate checkOut) {
        return bookings.findOverlapping(cabinId, checkIn, checkOut).stream()
                .flatMap(b -> b.getCheckIn().datesUntil(b.getCheckOut()))
                .filter(night -> !night.isBefore(checkIn) && night.isBefore(checkOut))
                .distinct().sorted().toList();
    }

    private static List<NightlyRateResponse> toRates(Quote q) {
        return q.nights().stream().map(n -> new NightlyRateResponse(n.night(), n.rate())).toList();
    }

    private static void requireValidKey(String key) {
        if (key == null || !KEY_FORMAT.matcher(key).matches()) {
            throw new BadRequestException("Invalid " + IDEMPOTENCY_HEADER,
                    Map.of(IDEMPOTENCY_HEADER, "must be 8-64 characters of letters, digits, '-' or '_' (a UUID is recommended)"));
        }
    }

    /** Same cabin + same body = same fingerprint. Hashed to a fixed-size value that is cheap to compare and safe to log. */
    static String fingerprint(Long cabinId, GuestBookingRequest r) {
        String canonical = String.join("|", String.valueOf(cabinId), String.valueOf(r.checkIn()),
                String.valueOf(r.checkOut()), String.valueOf(r.guests()), r.guestName(), r.phone());
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static GuestBookingResponse toResponse(IdempotencyRecord r) {
        Booking b = r.booking();
        Quote q = r.quote();
        return new GuestBookingResponse(b.getId(), b.getCabinId(), r.cabinName(), b.getCheckIn(), b.getCheckOut(),
                q.numberOfNights(), b.getGuests(), b.getGuestName(), b.getPhone(),
                toRates(q), q.total(), r.createdAt());
    }
}
