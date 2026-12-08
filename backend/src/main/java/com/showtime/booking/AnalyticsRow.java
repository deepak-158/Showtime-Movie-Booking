package com.showtime.booking;

import java.math.BigDecimal;
import java.time.Instant;

/** Lightweight projection used by owner reports: one row per confirmed booking. */
public record AnalyticsRow(Instant createdAt, BigDecimal totalAmount, BigDecimal foodAmount,
                           BigDecimal discountAmount, String seatLabels, String movieTitle, String theaterName) {
}
