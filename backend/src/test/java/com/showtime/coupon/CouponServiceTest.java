package com.showtime.coupon;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.showtime.common.ApiException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CouponServiceTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T06:00:00Z"), ZoneId.of("Asia/Kolkata"));
    private CouponRedemptionRepository redemptions;
    private CouponService service;

    @BeforeEach
    void setUp() {
        redemptions = mock(CouponRedemptionRepository.class);
        service = new CouponService(mock(CouponRepository.class), redemptions, clock);
    }

    private Coupon coupon(DiscountType type, String value, String max, String min) {
        Coupon c = new Coupon();
        c.setId(1L);
        c.setCode("TEST");
        c.setDiscountType(type);
        c.setDiscountValue(new BigDecimal(value));
        c.setMaxDiscount(max == null ? null : new BigDecimal(max));
        c.setMinAmount(new BigDecimal(min));
        c.setValidFrom(LocalDate.of(2026, 12, 1));
        c.setValidTo(LocalDate.of(2026, 12, 31));
        return c;
    }

    @Test
    void percentDiscountIsCappedByMaxDiscount() {
        Coupon c = coupon(DiscountType.PERCENT, "20", "150", "0");
        assertEquals(new BigDecimal("150.00"), service.evaluate(c, 9L, new BigDecimal("1000")));
        assertEquals(new BigDecimal("60.00"), service.evaluate(c, 9L, new BigDecimal("300")));
    }

    @Test
    void flatDiscountNeverExceedsTheTicketAmount() {
        Coupon c = coupon(DiscountType.FLAT, "100", null, "0");
        assertEquals(new BigDecimal("80.00"), service.evaluate(c, 9L, new BigDecimal("80")));
    }

    @Test
    void rejectsBelowMinimumExpiredInactiveAndRepeatUse() {
        assertThrows(ApiException.class,
                () -> service.evaluate(coupon(DiscountType.FLAT, "50", null, "500"), 9L, new BigDecimal("200")));

        Coupon expired = coupon(DiscountType.FLAT, "50", null, "0");
        expired.setValidTo(LocalDate.of(2026, 12, 7));
        assertThrows(ApiException.class, () -> service.evaluate(expired, 9L, new BigDecimal("200")));

        Coupon off = coupon(DiscountType.FLAT, "50", null, "0");
        off.setActive(false);
        assertThrows(ApiException.class, () -> service.evaluate(off, 9L, new BigDecimal("200")));

        Coupon used = coupon(DiscountType.FLAT, "50", null, "0");
        when(redemptions.existsByCouponIdAndUserId(1L, 9L)).thenReturn(true);
        assertThrows(ApiException.class, () -> service.evaluate(used, 9L, new BigDecimal("200")));
    }
}
