package com.showtime.review;

import com.showtime.booking.BookingRepository;
import com.showtime.booking.BookingStatus;
import com.showtime.common.ApiException;
import com.showtime.common.PageResponse;
import com.showtime.config.AppProperties;
import com.showtime.movie.Movie;
import com.showtime.movie.MovieRepository;
import com.showtime.review.ReviewDtos.*;
import com.showtime.user.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    private static final LocalDateTime FAR_FUTURE = LocalDateTime.of(9999, 12, 31, 0, 0);

    private final ReviewRepository reviews;
    private final MovieRepository movies;
    private final BookingRepository bookings;
    private final UserRepository users;
    private final AppProperties props;
    private final Clock clock;

    public PageResponse<ReviewDto> list(Long movieId, int page, int size) {
        if (!movies.existsById(movieId)) {
            throw ApiException.notFound("Movie not found");
        }
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.of(reviews.findByMovieId(movieId, pageable).map(ReviewDto::from));
    }

    public MyReviewDto mine(Long userId, Long movieId) {
        var existing = reviews.findByMovieIdAndUserId(movieId, userId).map(ReviewDto::from).orElse(null);
        boolean eligible = eligible(userId, movieId);
        String reason = eligible ? null
                : props.review().requireWatched()
                    ? "You can review this movie after you have watched it."
                    : "Book a ticket for this movie to leave a review.";
        return new MyReviewDto(eligible, reason, existing);
    }

    @Transactional
    public ReviewDto save(Long userId, Long movieId, ReviewRequest r) {
        Movie movie = movies.findByIdForUpdate(movieId).filter(Movie::isActive)
                .orElseThrow(() -> ApiException.notFound("Movie not found"));
        if (!eligible(userId, movieId)) {
            throw ApiException.forbidden("Only people with a ticket for this movie can review it");
        }
        Review review = reviews.findByMovieIdAndUserId(movieId, userId).orElseGet(() -> {
            Review created = new Review();
            created.setMovie(movie);
            created.setUser(users.getReferenceById(userId));
            return created;
        });
        review.setRating(r.rating());
        review.setComment(r.comment() == null || r.comment().isBlank() ? null : r.comment().trim());
        review.setUpdatedAt(Instant.now());
        reviews.saveAndFlush(review);
        refreshAggregate(movie);
        return ReviewDto.from(review);
    }

    @Transactional
    public void delete(Long userId, Long movieId) {
        Movie movie = movies.findByIdForUpdate(movieId).orElseThrow(() -> ApiException.notFound("Movie not found"));
        reviews.findByMovieIdAndUserId(movieId, userId).ifPresent(reviews::delete);
        reviews.flush();
        refreshAggregate(movie);
    }

    private boolean eligible(Long userId, Long movieId) {
        LocalDateTime cutoff = props.review().requireWatched() ? LocalDateTime.now(clock) : FAR_FUTURE;
        return bookings.hasTicket(userId, movieId, BookingStatus.CONFIRMED, cutoff);
    }

    private void refreshAggregate(Movie movie) {
        List<Object[]> rows = reviews.aggregate(movie.getId());
        Object[] row = rows.get(0);
        movie.setRatingAverage(BigDecimal.valueOf(((Number) row[0]).doubleValue()).setScale(2, RoundingMode.HALF_UP));
        movie.setRatingCount(((Number) row[1]).intValue());
    }
}
