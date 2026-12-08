package com.showtime.admin;

import java.math.BigDecimal;

public final class AdminDtos {
    private AdminDtos() {}

    public record StatsDto(long users, long movies, long theaters, long pendingTheaters, long confirmedBookings,
                           BigDecimal revenue) {}

    public record EnabledRequest(boolean enabled) {}
}
