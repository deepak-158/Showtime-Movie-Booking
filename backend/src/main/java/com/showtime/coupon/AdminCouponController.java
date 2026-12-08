package com.showtime.coupon;

import com.showtime.common.PageResponse;
import com.showtime.coupon.CouponDtos.ActiveRequest;
import com.showtime.coupon.CouponDtos.CouponDto;
import com.showtime.coupon.CouponDtos.CouponRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/coupons")
@RequiredArgsConstructor
public class AdminCouponController {

    private final CouponService coupons;

    @GetMapping
    public PageResponse<CouponDto> list(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        return coupons.list(page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CouponDto create(@Valid @RequestBody CouponRequest r) {
        return coupons.create(r);
    }

    @PutMapping("/{id}/active")
    public CouponDto setActive(@PathVariable Long id, @RequestBody ActiveRequest r) {
        return coupons.setActive(id, r.active());
    }
}
