package com.showtime.coupon;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class CouponDtos {
    private CouponDtos() {}

    public record CouponRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9]{3,20}", message = "Use 3 to 20 letters or digits") String code,
            @Size(max = 200) String description,
            @NotNull DiscountType type,
            @NotNull @DecimalMin("0.01") BigDecimal value,
            @DecimalMin("0.01") BigDecimal maxDiscount,
            @DecimalMin("0") BigDecimal minAmount,
            @NotNull LocalDate validFrom,
            @NotNull LocalDate validTo,
            @Min(1) Integer usageLimit) {}

    public record CouponDto(Long id, String code, String description, DiscountType type, BigDecimal value,
                            BigDecimal maxDiscount, BigDecimal minAmount, LocalDate validFrom, LocalDate validTo,
                            Integer usageLimit, int usedCount, boolean active) {
        public static CouponDto from(Coupon c) {
            return new CouponDto(c.getId(), c.getCode(), c.getDescription(), c.getDiscountType(), c.getDiscountValue(),
                    c.getMaxDiscount(), c.getMinAmount(), c.getValidFrom(), c.getValidTo(), c.getUsageLimit(),
                    c.getUsedCount(), c.isActive());
        }
    }

    public record ApplyCouponRequest(@NotBlank String code) {}

    public record ActiveRequest(boolean active) {}
}
