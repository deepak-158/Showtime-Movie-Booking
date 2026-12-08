package com.showtime.show;

import com.showtime.common.ApiException;
import com.showtime.config.AppProperties;
import com.showtime.movie.Movie;
import com.showtime.movie.MovieRepository;
import com.showtime.show.ShowDtos.*;
import com.showtime.theater.Screen;
import com.showtime.theater.ScreenRepository;
import com.showtime.theater.Theater;
import com.showtime.theater.TheaterRepository;
import com.showtime.theater.TheaterStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShowService {

    /** Time to clean the hall between two shows. */
    private static final int TURNAROUND_MINUTES = 15;

    private final ShowRepository shows;
    private final ShowSeatRepository showSeats;
    private final ScreenRepository screens;
    private final MovieRepository movies;
    private final TheaterRepository theaters;
    private final AppProperties props;
    private final Clock clock;

    public List<String> cities() {
        return theaters.findCitiesByStatus(TheaterStatus.APPROVED);
    }

    public List<ShowDto> search(Long movieId, String city, LocalDate date) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime from = date.atStartOfDay().isBefore(now) ? now : date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        return withAvailability(shows.search(movieId, city, from, to, ShowStatus.SCHEDULED));
    }

    public SeatMapDto seatMap(Long showId) {
        Show show = shows.findById(showId).orElseThrow(() -> ApiException.notFound("Show not found"));
        Instant now = clock.instant();
        List<SeatDto> seats = showSeats.findSeatMap(showId).stream()
                .map(ss -> new SeatDto(ss.getId(), ss.getSeat().getRowLabel(), ss.getSeat().getSeatNumber(),
                        ss.getSeat().getSeatType(), ss.getPrice(), ss.effectiveStatus(now)))
                .toList();
        long free = seats.stream().filter(s -> s.status() == SeatStatus.AVAILABLE).count();
        return new SeatMapDto(ShowDto.from(show, (int) free), seats,
                props.booking().maxSeats(), props.booking().holdMinutes());
    }

    @Transactional
    public ShowDto create(Long ownerId, ShowRequest r) {
        Screen screen = screens.findById(r.screenId()).orElseThrow(() -> ApiException.notFound("Screen not found"));
        Theater theater = screen.getTheater();
        if (!theater.getOwner().getId().equals(ownerId)) {
            throw ApiException.forbidden("This screen belongs to another owner");
        }
        if (theater.getStatus() != TheaterStatus.APPROVED) {
            throw ApiException.conflict("The theater is not approved yet");
        }
        Movie movie = movies.findById(r.movieId()).filter(Movie::isActive)
                .orElseThrow(() -> ApiException.notFound("Movie not found"));
        if (!r.startTime().isAfter(LocalDateTime.now(clock))) {
            throw ApiException.badRequest("A show must start in the future");
        }
        LocalDateTime end = r.startTime().plusMinutes(movie.getDurationMinutes() + TURNAROUND_MINUTES);
        // Friendly early check. The database exclusion constraint is the real guarantee under concurrency.
        if (shows.existsOverlap(screen.getId(), ShowStatus.SCHEDULED, r.startTime(), end)) {
            throw ApiException.conflict("Another show already uses this screen at that time");
        }
        Show show = shows.save(new Show(movie, screen, r.startTime(), end, r.basePrice()));
        showSeats.createForShow(show.getId(), screen.getId(), r.basePrice(), props.booking().premiumMultiplier());
        return ShowDto.from(show, screen.capacity());
    }

    @Transactional
    public void cancel(Long ownerId, Long showId) {
        Show show = shows.findById(showId).orElseThrow(() -> ApiException.notFound("Show not found"));
        if (!show.getScreen().getTheater().getOwner().getId().equals(ownerId)) {
            throw ApiException.forbidden("This show belongs to another owner");
        }
        if (showSeats.countActive(showId, SeatStatus.BOOKED, SeatStatus.LOCKED, clock.instant()) > 0) {
            throw ApiException.conflict("This show has bookings and cannot be cancelled here");
        }
        show.setStatus(ShowStatus.CANCELLED);
    }

    private List<ShowDto> withAvailability(List<Show> list) {
        Map<Long, Integer> available = availability(list.stream().map(Show::getId).toList());
        return list.stream().map(s -> ShowDto.from(s, available.getOrDefault(s.getId(), 0))).toList();
    }

    private Map<Long, Integer> availability(Collection<Long> showIds) {
        Map<Long, Integer> result = new HashMap<>();
        if (showIds.isEmpty()) {
            return result;
        }
        for (Object[] row : showSeats.countAvailable(showIds, SeatStatus.AVAILABLE, SeatStatus.LOCKED, clock.instant())) {
            result.put((Long) row[0], ((Long) row[1]).intValue());
        }
        return result;
    }
}
