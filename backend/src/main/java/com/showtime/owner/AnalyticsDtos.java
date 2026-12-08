package com.showtime.owner;

import com.showtime.show.ShowDtos.ShowDto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}

    /** One show with how full it is and what it earned. */
    public record OwnerShowDto(ShowDto show, int capacity, int booked, int occupancyPercent, BigDecimal revenue) {}

    public record DailyPoint(LocalDate date, BigDecimal revenue, int tickets) {}

    public record RankRow(String name, int tickets, BigDecimal revenue) {}

    public record SummaryDto(int days, BigDecimal revenue, BigDecimal foodRevenue, BigDecimal discountsGiven,
                             int tickets, int bookings, BigDecimal averageOrder, List<DailyPoint> daily,
                             List<RankRow> topMovies, List<RankRow> byTheater) {}
}
