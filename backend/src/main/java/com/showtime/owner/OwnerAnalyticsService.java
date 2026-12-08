package com.showtime.owner;

import com.showtime.booking.AnalyticsRow;
import com.showtime.booking.BookingRepository;
import com.showtime.booking.BookingStatus;
import com.showtime.common.PageResponse;
import com.showtime.owner.AnalyticsDtos.*;
import com.showtime.show.SeatStatus;
import com.showtime.show.Show;
import com.showtime.show.ShowDtos.ShowDto;
import com.showtime.show.ShowRepository;
import com.showtime.show.ShowSeatRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reports for a theater owner. Aggregation here runs in memory over one owner's confirmed bookings,
 * which is fine at theater scale. For a very large chain, move it into SQL (GROUP BY) or a reporting view.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OwnerAnalyticsService {

    private final ShowRepository shows;
    private final ShowSeatRepository showSeats;
    private final BookingRepository bookings;
    private final Clock clock;

    public PageResponse<OwnerShowDto> shows(Long ownerId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        var result = shows.findByOwner(ownerId, pageable);
        List<Long> ids = result.getContent().stream().map(Show::getId).toList();

        Map<Long, Long> booked = new HashMap<>();
        Map<Long, BigDecimal> revenue = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : showSeats.countByShow(ids, SeatStatus.BOOKED)) {
                booked.put((Long) row[0], (Long) row[1]);
            }
            for (Object[] row : bookings.revenueByShow(ids, BookingStatus.CONFIRMED)) {
                revenue.put((Long) row[0], (BigDecimal) row[1]);
            }
        }
        return PageResponse.of(result.map(s -> {
            int capacity = s.getScreen().capacity();
            int sold = booked.getOrDefault(s.getId(), 0L).intValue();
            int percent = capacity == 0 ? 0 : Math.round(sold * 100f / capacity);
            return new OwnerShowDto(ShowDto.from(s, capacity - sold), capacity, sold, percent,
                    revenue.getOrDefault(s.getId(), BigDecimal.ZERO));
        }));
    }

    public SummaryDto summary(Long ownerId, int days) {
        int range = Math.min(Math.max(days, 1), 365);
        ZoneId zone = clock.getZone();
        LocalDate today = LocalDate.now(clock);
        LocalDate firstDay = today.minusDays(range - 1L);
        Instant from = firstDay.atStartOfDay(zone).toInstant();
        Instant to = today.plusDays(1).atStartOfDay(zone).toInstant();

        List<AnalyticsRow> rows = bookings.analyticsRows(ownerId, BookingStatus.CONFIRMED, from, to);

        Map<LocalDate, BigDecimal> revenueByDay = new TreeMap<>();
        Map<LocalDate, Integer> ticketsByDay = new TreeMap<>();
        Map<String, int[]> movieTickets = new HashMap<>();
        Map<String, BigDecimal> movieRevenue = new HashMap<>();
        Map<String, int[]> theaterTickets = new HashMap<>();
        Map<String, BigDecimal> theaterRevenue = new HashMap<>();
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal food = BigDecimal.ZERO;
        BigDecimal discounts = BigDecimal.ZERO;
        int tickets = 0;

        for (AnalyticsRow r : rows) {
            int seats = r.seatLabels().split(",").length;
            LocalDate day = r.createdAt().atZone(zone).toLocalDate();
            revenue = revenue.add(r.totalAmount());
            food = food.add(r.foodAmount());
            discounts = discounts.add(r.discountAmount());
            tickets += seats;
            revenueByDay.merge(day, r.totalAmount(), BigDecimal::add);
            ticketsByDay.merge(day, seats, Integer::sum);
            movieTickets.computeIfAbsent(r.movieTitle(), k -> new int[1])[0] += seats;
            movieRevenue.merge(r.movieTitle(), r.totalAmount(), BigDecimal::add);
            theaterTickets.computeIfAbsent(r.theaterName(), k -> new int[1])[0] += seats;
            theaterRevenue.merge(r.theaterName(), r.totalAmount(), BigDecimal::add);
        }

        List<DailyPoint> daily = new ArrayList<>();
        for (LocalDate d = firstDay; !d.isAfter(today); d = d.plusDays(1)) {
            daily.add(new DailyPoint(d, revenueByDay.getOrDefault(d, BigDecimal.ZERO), ticketsByDay.getOrDefault(d, 0)));
        }
        BigDecimal average = rows.isEmpty() ? BigDecimal.ZERO
                : revenue.divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP);

        return new SummaryDto(range, revenue, food, discounts, tickets, rows.size(), average, daily,
                rank(movieTickets, movieRevenue, 5), rank(theaterTickets, theaterRevenue, 10));
    }

    private static List<RankRow> rank(Map<String, int[]> tickets, Map<String, BigDecimal> revenue, int limit) {
        return revenue.entrySet().stream()
                .map(e -> new RankRow(e.getKey(), tickets.get(e.getKey())[0], e.getValue()))
                .sorted(Comparator.comparing(RankRow::revenue).reversed())
                .limit(limit)
                .toList();
    }
}
