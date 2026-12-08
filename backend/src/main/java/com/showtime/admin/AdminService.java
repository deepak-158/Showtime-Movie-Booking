package com.showtime.admin;

import com.showtime.admin.AdminDtos.StatsDto;
import com.showtime.booking.BookingRepository;
import com.showtime.booking.BookingStatus;
import com.showtime.common.ApiException;
import com.showtime.common.PageResponse;
import com.showtime.movie.MovieRepository;
import com.showtime.theater.Theater;
import com.showtime.theater.TheaterDtos.TheaterDto;
import com.showtime.theater.TheaterRepository;
import com.showtime.theater.TheaterStatus;
import com.showtime.user.Role;
import com.showtime.user.User;
import com.showtime.user.UserDto;
import com.showtime.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminService {

    private final UserRepository users;
    private final MovieRepository movies;
    private final TheaterRepository theaters;
    private final BookingRepository bookings;

    public StatsDto stats() {
        return new StatsDto(users.count(), movies.count(), theaters.count(),
                theaters.countByStatus(TheaterStatus.PENDING),
                bookings.countByStatus(BookingStatus.CONFIRMED),
                bookings.revenue(BookingStatus.CONFIRMED));
    }

    public PageResponse<TheaterDto> theaters(TheaterStatus status, int page, int size) {
        Pageable pageable = pageable(page, size, "createdAt");
        var result = status == null ? theaters.findAllBy(pageable) : theaters.findByStatus(status, pageable);
        return PageResponse.of(result.map(TheaterDto::from));
    }

    @Transactional
    public TheaterDto reviewTheater(Long theaterId, TheaterStatus decision) {
        if (decision == TheaterStatus.PENDING) {
            throw ApiException.badRequest("Choose approve or reject");
        }
        Theater t = theaters.findById(theaterId).orElseThrow(() -> ApiException.notFound("Theater not found"));
        t.setStatus(decision);
        return TheaterDto.from(t);
    }

    public PageResponse<UserDto> users(String q, int page, int size) {
        String term = q == null ? "" : q.trim();
        return PageResponse.of(users
                .findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(term, term, pageable(page, size, "id"))
                .map(UserDto::from));
    }

    @Transactional
    public UserDto setEnabled(Long adminId, Long userId, boolean enabled) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        if (u.getRole() == Role.ADMIN || u.getId().equals(adminId)) {
            throw ApiException.badRequest("Admin accounts cannot be disabled here");
        }
        u.setEnabled(enabled);
        return UserDto.from(u);
    }

    private static Pageable pageable(int page, int size, String sortBy) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, sortBy));
    }
}
