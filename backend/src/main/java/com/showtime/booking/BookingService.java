package com.showtime.booking;

import com.showtime.booking.BookingDtos.*;
import com.showtime.common.ApiException;
import com.showtime.common.PageResponse;
import com.showtime.common.QrCodeService;
import com.showtime.config.AppProperties;
import com.showtime.coupon.Coupon;
import com.showtime.coupon.CouponService;
import com.showtime.food.FoodItem;
import com.showtime.food.FoodItemRepository;
import com.showtime.payment.PaymentGateway;
import com.showtime.payment.PaymentGateway.PaymentResult;
import com.showtime.show.SeatStatus;
import com.showtime.show.SeatsChangedEvent;
import com.showtime.show.SeatsChangedEvent.SeatChange;
import com.showtime.show.Show;
import com.showtime.show.ShowRepository;
import com.showtime.show.ShowSeat;
import com.showtime.show.ShowSeatRepository;
import com.showtime.show.ShowStatus;
import com.showtime.user.User;
import com.showtime.user.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Booking lifecycle: hold (seats LOCKED, 5 minutes) -> add snacks and a coupon -> pay (seats BOOKED),
 * or cancel/expire (seats released).
 *
 * Double-booking is prevented by SELECT ... FOR UPDATE on the show_seat rows inside one transaction.
 * Whoever gets the row lock first wins; the second request sees the seat as taken and gets a 409.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookings;
    private final ShowRepository shows;
    private final ShowSeatRepository showSeats;
    private final UserRepository users;
    private final FoodItemRepository foodItems;
    private final CouponService coupons;
    private final PaymentGateway payments;
    private final QrCodeService qrCodes;
    private final ApplicationEventPublisher events;
    private final AppProperties props;
    private final Clock clock;

    // ---------- hold ----------

    @Transactional
    public BookingDto hold(Long userId, HoldRequest r) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Please log in again"));
        if (!user.isEnabled()) {
            throw ApiException.forbidden("This account has been disabled");
        }
        if (props.auth().requireVerifiedEmail() && !user.isEmailVerified()) {
            throw ApiException.forbidden("Please verify your email before booking. Check your inbox for the link.");
        }
        Show show = shows.findById(r.showId()).orElseThrow(() -> ApiException.notFound("Show not found"));
        if (show.getStatus() != ShowStatus.SCHEDULED || !show.getStartTime().isAfter(LocalDateTime.now(clock))) {
            throw ApiException.conflict("Booking is closed for this show");
        }
        Set<Long> ids = new LinkedHashSet<>(r.showSeatIds());
        int max = props.booking().maxSeats();
        if (ids.size() > max) {
            throw ApiException.badRequest("You can book up to " + max + " seats at a time");
        }

        List<ShowSeat> seats = showSeats.lockByIds(ids, show.getId());
        if (seats.size() != ids.size()) {
            throw ApiException.badRequest("Some of the selected seats do not belong to this show");
        }
        Instant now = clock.instant();
        for (ShowSeat s : seats) {
            if (!s.isAvailableAt(now)) {
                throw ApiException.conflict("Seat " + s.getSeat().label() + " was just taken. Please pick another.");
            }
        }

        Booking b = new Booking();
        b.setReference(newReference());
        b.setUser(user);
        b.setShow(show);
        b.setStatus(BookingStatus.PENDING);
        b.setExpiresAt(now.plus(Duration.ofMinutes(props.booking().holdMinutes())));
        b.setTicketAmount(seats.stream().map(ShowSeat::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add));
        b.recalculate();
        b.setSeatLabels(seats.stream().map(s -> s.getSeat().label()).collect(Collectors.joining(",")));
        bookings.save(b);

        seats.forEach(s -> s.lock(b, b.getExpiresAt()));
        publishSeats(show.getId(), seats, SeatStatus.LOCKED);
        return BookingDto.from(b);
    }

    // ---------- snacks and coupon (only while the hold is live) ----------

    @Transactional
    public BookingDto setFood(Long userId, Long bookingId, FoodOrderRequest r) {
        Booking b = openBooking(userId, bookingId);
        Long theaterId = b.getShow().getScreen().getTheater().getId();

        Map<Long, Integer> wanted = new HashMap<>();
        for (FoodSelection line : r.items()) {
            if (line.quantity() > 0) {
                wanted.merge(line.foodItemId(), line.quantity(), Integer::sum);
            }
        }
        List<FoodItem> items = foodItems.findAllById(wanted.keySet());
        if (items.size() != wanted.size()) {
            throw ApiException.badRequest("Some of those items are not on the menu");
        }
        BigDecimal total = BigDecimal.ZERO;
        b.getFoodItems().clear();
        for (FoodItem item : items) {
            if (!item.isActive() || !item.getTheater().getId().equals(theaterId)) {
                throw ApiException.badRequest(item.getName() + " is not available at this theater");
            }
            int qty = Math.min(wanted.get(item.getId()), 10);
            b.getFoodItems().add(new BookingFoodItem(b, item.getName(), item.getPrice(), qty));
            total = total.add(item.getPrice().multiply(BigDecimal.valueOf(qty)));
        }
        b.setFoodAmount(total);
        b.recalculate();
        return BookingDto.from(b);
    }

    @Transactional
    public BookingDto applyCoupon(Long userId, Long bookingId, String code) {
        Booking b = openBooking(userId, bookingId);
        Coupon coupon = coupons.find(code);
        BigDecimal discount = coupons.evaluate(coupon, userId, b.getTicketAmount());
        b.setCouponCode(coupon.getCode());
        b.setDiscountAmount(discount);
        b.recalculate();
        return BookingDto.from(b);
    }

    @Transactional
    public BookingDto removeCoupon(Long userId, Long bookingId) {
        Booking b = openBooking(userId, bookingId);
        b.setCouponCode(null);
        b.setDiscountAmount(BigDecimal.ZERO);
        b.recalculate();
        return BookingDto.from(b);
    }

    // ---------- pay ----------

    @Transactional
    public BookingDto pay(Long userId, Long bookingId, PayRequest r) {
        Booking b = owned(userId, bookingId);
        if (b.getStatus() == BookingStatus.CONFIRMED) {
            return BookingDto.from(b);                       // idempotent: a double click never charges twice
        }
        if (b.getStatus() != BookingStatus.PENDING) {
            throw ApiException.conflict("This booking is " + b.getStatus().name().toLowerCase());
        }
        Instant now = clock.instant();
        if (!b.getExpiresAt().isAfter(now)) {
            throw ApiException.conflict("Your seat hold expired. Please select seats again.");
        }
        if (b.getShow().getStatus() != ShowStatus.SCHEDULED) {
            throw ApiException.conflict("This show was cancelled");
        }

        List<ShowSeat> seats = showSeats.lockByBooking(b.getId());
        if (seats.isEmpty() || seats.stream().anyMatch(s -> s.getStatus() != SeatStatus.LOCKED)) {
            throw ApiException.conflict("Your seat hold is no longer valid. Please select seats again.");
        }

        // Coupon first: its usage counter is incremented atomically, and if payment fails below,
        // the whole transaction (including the redemption) rolls back.
        if (b.getCouponCode() != null) {
            Coupon coupon = coupons.find(b.getCouponCode());
            coupons.redeem(coupon, userId, b.getId(), b.getTicketAmount(), b.getDiscountAmount());
        }

        // The gateway sits behind an interface. A real integration would charge outside this transaction
        // (create order, wait for webhook, then confirm) so row locks are never held during a network call.
        PaymentResult result = payments.charge(b.getReference(), b.getTotalAmount(), r.method());
        if (!result.success()) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, result.message());
        }

        seats.forEach(ShowSeat::confirm);
        b.setStatus(BookingStatus.CONFIRMED);
        b.setPaymentReference(result.reference());
        publishSeats(b.getShow().getId(), seats, SeatStatus.BOOKED);

        BookingDto dto = BookingDto.from(b);
        events.publishEvent(new BookingConfirmedEvent(dto, b.getUser().getEmail(), b.getUser().getPhone()));
        return dto;
    }

    // ---------- cancel ----------

    @Transactional
    public BookingDto cancel(Long userId, Long bookingId) {
        Booking b = owned(userId, bookingId);
        if (b.getStatus() != BookingStatus.PENDING && b.getStatus() != BookingStatus.CONFIRMED) {
            throw ApiException.conflict("This booking is already " + b.getStatus().name().toLowerCase());
        }
        boolean wasConfirmed = b.getStatus() == BookingStatus.CONFIRMED;
        if (wasConfirmed) {
            if (b.getCheckedInAt() != null) {
                throw ApiException.conflict("This ticket has already been used");
            }
            LocalDateTime cutoff = LocalDateTime.now(clock).plusHours(props.booking().cancelCutoffHours());
            if (b.getShow().getStartTime().isBefore(cutoff)) {
                throw ApiException.conflict("Cancellation closes " + props.booking().cancelCutoffHours()
                        + " hours before the show");
            }
        }
        // Only seats still pointing at this booking are released; a lapsed hold may already belong to someone else.
        List<ShowSeat> released = showSeats.lockByBooking(b.getId());
        released.forEach(ShowSeat::release);
        if (wasConfirmed) {
            coupons.release(b.getId());
        }
        b.setStatus(BookingStatus.CANCELLED);
        if (!released.isEmpty()) {
            publishSeats(b.getShow().getId(), released, SeatStatus.AVAILABLE);
        }
        return BookingDto.from(b);
    }

    // ---------- reads ----------

    @Transactional(readOnly = true)
    public BookingDto get(Long userId, Long bookingId) {
        return BookingDto.from(owned(userId, bookingId));
    }

    @Transactional(readOnly = true)
    public List<BookingDto> mine(Long userId) {
        return bookings.findForUser(userId).stream().map(BookingDto::from).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingDto> forOwner(Long ownerId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return PageResponse.of(bookings.findForOwner(ownerId, BookingStatus.CONFIRMED, pageable).map(BookingDto::from));
    }

    /** QR code image for a confirmed ticket. The code is the booking reference, which the theater checks at entry. */
    @Transactional(readOnly = true)
    public byte[] qr(Long userId, Long bookingId) {
        Booking b = owned(userId, bookingId);
        if (b.getStatus() != BookingStatus.CONFIRMED) {
            throw ApiException.conflict("A QR code is issued once the booking is confirmed");
        }
        return qrCodes.png(b.getReference(), 320);
    }

    // ---------- theater check-in ----------

    @Transactional
    public BookingDto checkIn(Long ownerId, String reference) {
        Booking b = bookings.findByReferenceForOwner(reference.trim().toUpperCase(), ownerId)
                .orElseThrow(() -> ApiException.notFound("No booking with this code at your theaters"));
        if (b.getStatus() != BookingStatus.CONFIRMED) {
            throw ApiException.conflict("This booking is " + b.getStatus().name().toLowerCase());
        }
        if (b.getShow().getStatus() != ShowStatus.SCHEDULED) {
            throw ApiException.conflict("This show was cancelled");
        }
        if (!b.getShow().getStartTime().toLocalDate().equals(LocalDateTime.now(clock).toLocalDate())) {
            throw ApiException.conflict("This ticket is for " + b.getShow().getStartTime().toLocalDate());
        }
        if (b.getCheckedInAt() != null) {
            throw ApiException.conflict("Already checked in earlier");
        }
        b.setCheckedInAt(clock.instant());
        return BookingDto.from(b);
    }

    // ---------- scheduler ----------

    /** Called by the scheduler. Idempotent, so it is safe if several instances run it at once. */
    @Transactional
    public int expireStaleHolds() {
        Instant now = clock.instant();
        List<Long> affectedShows = showSeats.findShowIdsWithLapsedHolds(SeatStatus.LOCKED, now);
        int seats = showSeats.releaseExpired(SeatStatus.AVAILABLE, SeatStatus.LOCKED, now);
        int expired = bookings.expirePending(BookingStatus.PENDING, BookingStatus.EXPIRED, now);
        affectedShows.forEach(id -> events.publishEvent(SeatsChangedEvent.refresh(id)));
        if (seats > 0 || expired > 0) {
            log.info("Released {} lapsed seat holds, expired {} bookings", seats, expired);
        }
        return expired;
    }

    // ---------- helpers ----------

    private Booking owned(Long userId, Long bookingId) {
        return bookings.findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> ApiException.notFound("Booking not found"));
    }

    /** A booking the customer can still change: pending and inside its hold window. */
    private Booking openBooking(Long userId, Long bookingId) {
        Booking b = owned(userId, bookingId);
        if (b.getStatus() != BookingStatus.PENDING || !b.getExpiresAt().isAfter(clock.instant())) {
            throw ApiException.conflict("This booking can no longer be changed");
        }
        return b;
    }

    private void publishSeats(Long showId, List<ShowSeat> seats, SeatStatus status) {
        events.publishEvent(new SeatsChangedEvent(showId,
                seats.stream().map(s -> new SeatChange(s.getId(), status)).toList()));
    }

    private static String newReference() {
        return "BK" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
