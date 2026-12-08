package com.showtime.coupon;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    Optional<Coupon> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    /** Atomic: two people racing for the last redemption cannot both succeed. Returns 0 when the limit is reached. */
    @Modifying
    @Query("update Coupon c set c.usedCount = c.usedCount + 1 where c.id = :id and (c.usageLimit is null or c.usedCount < c.usageLimit)")
    int tryIncrementUsage(Long id);

    @Modifying
    @Query("update Coupon c set c.usedCount = c.usedCount - 1 where c.id = :id and c.usedCount > 0")
    int decrementUsage(Long id);
}
