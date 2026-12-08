package com.showtime.show;

import com.showtime.theater.SeatType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ShowDtos {
    private ShowDtos() {}

    public record ShowRequest(
            @NotNull Long screenId,
            @NotNull Long movieId,
            @NotNull LocalDateTime startTime,
            @NotNull @DecimalMin("1.00") BigDecimal basePrice) {}

    public record ShowDto(Long id, Long movieId, String movieTitle, Long theaterId, String theaterName, String city,
                          Long screenId, String screenName, LocalDateTime startTime, LocalDateTime endTime,
                          BigDecimal basePrice, ShowStatus status, Integer availableSeats) {
        public static ShowDto from(Show s, Integer availableSeats) {
            var screen = s.getScreen();
            var theater = screen.getTheater();
            return new ShowDto(s.getId(), s.getMovie().getId(), s.getMovie().getTitle(), theater.getId(),
                    theater.getName(), theater.getCity(), screen.getId(), screen.getName(), s.getStartTime(),
                    s.getEndTime(), s.getBasePrice(), s.getStatus(), availableSeats);
        }
    }

    public record SeatDto(Long id, String row, int number, SeatType type, BigDecimal price, SeatStatus status) {}

    public record SeatMapDto(ShowDto show, List<SeatDto> seats, int maxSeats, int holdMinutes) {}
}
