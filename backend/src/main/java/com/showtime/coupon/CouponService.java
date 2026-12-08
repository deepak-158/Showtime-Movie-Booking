package com.showtime.coupon;

import com.showtime.common.ApiException;
import com.showtime.common.PageResponse;
import com.showtime.coupon.CouponDtos.CouponDto;
import com.showtime.coupon.CouponDtos.CouponRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CouponService {

    private final CouponRepository coupons;
    private final CouponRedemptionRepository redemptions;
    private final Clock clock;

    // ---------- admin ----------

    public PageResponse<CouponDto> list(int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.of(coupons.findAll(pageable).map(CouponDto::from));
    }

    @Transactional
    public CouponDto create(CouponRequest r) {
        String code = r.code().trim().toUpperCase();
        if (coupons.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("A coupon with this code already exists");
        }
        if (r.validTo().isBefore(r.validFrom())) {
            throw ApiException.badRequest("The end date cannot be before the start date");
        }
        if (r.type() == DiscountType.PERCENT && r.value().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw ApiException.badRequest("A percentage discount cannot be more than 100");
        }
        Coupon c = new Coupon();
        c.setCode(code);
        c.setDescription(r.description());
        c.setDiscountType(r.type());
        c.setDiscountValue(r.value());
        c.setMaxDiscount(r.maxDiscount());
        c.setMinAmount(r.minAmount() == null ? BigDecimal.ZERO : r.minAmount());
        c.setValidFrom(r.validFrom());
        c.setValidTo(r.validTo());
        c.setUsageLimit(r.usageLimit());
        return CouponDto.from(coupons.save(c));
    }

    @Transactional
    public CouponDto setActive(Long id, boolean active) {
        Coupon c = coupons.findById(id).orElseThrow(() -> ApiException.notFound("Coupon not found"));
        c.setActive(active);
        return CouponDto.from(c);
    }

    // ---------- used by the booking flow ----------

    public Coupon find(String code) {
        return coupons.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> ApiException.badRequest("That coupon code is not valid"));
    }

    /** Checks every rule and returns the discount in rupees. Throws with a readable reason otherwise. */
    public BigDecimal evaluate(Coupon c, Long userId, BigDecimal ticketAmount) {
        LocalDate today = LocalDate.now(clock);
        if (!c.isActive() || today.isBefore(c.getValidFrom()) || today.isAfter(c.getValidTo())) {
            throw ApiException.badRequest("This coupon is not active right now");
        }
        if (c.getUsageLimit() != null && c.getUsedCount() >= c.getUsageLimit()) {
            throw ApiException.badRequest("This coupon has been fully redeemed");
        }
        if (ticketAmount.compareTo(c.getMinAmount()) < 0) {
            throw ApiException.badRequest("Spend at least " + c.getMinAmount().stripTrailingZeros().toPlainString()
                    + " on tickets to use this coupon");
        }
        if (redemptions.existsByCouponIdAndUserId(c.getId(), userId)) {
            throw ApiException.badRequest("You have already used this coupon");
        }
        BigDecimal discount = c.getDiscountType() == DiscountType.PERCENT
                ? ticketAmount.multiply(c.getDiscountValue()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : c.getDiscountValue();
        if (c.getMaxDiscount() != null) {
            discount = discount.min(c.getMaxDiscount());
        }
        return discount.min(ticketAmount).setScale(2, RoundingMode.HALF_UP);
    }

    /** Called inside the payment transaction. If payment then fails, this rolls back with it. */
    @Transactional
    public void redeem(Coupon c, Long userId, Long bookingId, BigDecimal ticketAmount, BigDecimal appliedDiscount) {
        if (evaluate(c, userId, ticketAmount).compareTo(appliedDiscount) != 0) {
            throw ApiException.conflict("The coupon terms changed. Remove it and apply it again.");
        }
        if (coupons.tryIncrementUsage(c.getId()) == 0) {
            throw ApiException.conflict("This coupon was just fully redeemed");
        }
        redemptions.save(new CouponRedemption(c.getId(), userId, bookingId));
    }

    /** A cancelled booking gives its coupon back. */
    @Transactional
    public void release(Long bookingId) {
        redemptions.findByBookingId(bookingId).ifPresent(r -> {
            coupons.decrementUsage(r.getCouponId());
            redemptions.delete(r);
        });
    }
}
