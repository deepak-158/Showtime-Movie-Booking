package com.showtime.admin;

import com.showtime.admin.AdminDtos.EnabledRequest;
import com.showtime.admin.AdminDtos.StatsDto;
import com.showtime.common.PageResponse;
import com.showtime.security.AuthUser;
import com.showtime.theater.TheaterDtos.TheaterDto;
import com.showtime.theater.TheaterStatus;
import com.showtime.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService admin;

    @GetMapping("/stats")
    public StatsDto stats() {
        return admin.stats();
    }

    @GetMapping("/theaters")
    public PageResponse<TheaterDto> theaters(@RequestParam(required = false) TheaterStatus status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return admin.theaters(status, page, size);
    }

    @PostMapping("/theaters/{id}/approve")
    public TheaterDto approve(@PathVariable Long id) {
        return admin.reviewTheater(id, TheaterStatus.APPROVED);
    }

    @PostMapping("/theaters/{id}/reject")
    public TheaterDto reject(@PathVariable Long id) {
        return admin.reviewTheater(id, TheaterStatus.REJECTED);
    }

    @GetMapping("/users")
    public PageResponse<UserDto> users(@RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return admin.users(q, page, size);
    }

    @PutMapping("/users/{id}/enabled")
    public UserDto setEnabled(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                              @RequestBody EnabledRequest r) {
        return admin.setEnabled(me.id(), id, r.enabled());
    }
}
