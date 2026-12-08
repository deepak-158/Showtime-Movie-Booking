package com.showtime.booking;

import com.showtime.booking.BookingDtos.*;
import com.showtime.coupon.CouponDtos.ApplyCouponRequest;
import com.showtime.security.AuthUser;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookings;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingDto hold(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody HoldRequest r) {
        return bookings.hold(me.id(), r);
    }

    @GetMapping
    public List<BookingDto> mine(@AuthenticationPrincipal AuthUser me) {
        return bookings.mine(me.id());
    }

    @GetMapping("/{id}")
    public BookingDto get(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return bookings.get(me.id(), id);
    }

    @PutMapping("/{id}/food")
    public BookingDto setFood(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                              @Valid @RequestBody FoodOrderRequest r) {
        return bookings.setFood(me.id(), id, r);
    }

    @PostMapping("/{id}/coupon")
    public BookingDto applyCoupon(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                  @Valid @RequestBody ApplyCouponRequest r) {
        return bookings.applyCoupon(me.id(), id, r.code());
    }

    @DeleteMapping("/{id}/coupon")
    public BookingDto removeCoupon(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return bookings.removeCoupon(me.id(), id);
    }

    @PostMapping("/{id}/pay")
    public BookingDto pay(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                          @Valid @RequestBody PayRequest r) {
        return bookings.pay(me.id(), id, r);
    }

    @PostMapping("/{id}/cancel")
    public BookingDto cancel(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return bookings.cancel(me.id(), id);
    }

    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qr(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .contentType(MediaType.IMAGE_PNG)
                .body(bookings.qr(me.id(), id));
    }
}
