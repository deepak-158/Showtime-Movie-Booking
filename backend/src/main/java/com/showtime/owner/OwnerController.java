package com.showtime.owner;

import com.showtime.booking.BookingDtos.BookingDto;
import com.showtime.booking.BookingDtos.CheckInRequest;
import com.showtime.booking.BookingService;
import com.showtime.common.PageResponse;
import com.showtime.food.FoodDtos.FoodDto;
import com.showtime.food.FoodDtos.FoodRequest;
import com.showtime.food.FoodService;
import com.showtime.owner.AnalyticsDtos.OwnerShowDto;
import com.showtime.owner.AnalyticsDtos.SummaryDto;
import com.showtime.security.AuthUser;
import com.showtime.show.ShowDtos.ShowDto;
import com.showtime.show.ShowDtos.ShowRequest;
import com.showtime.show.ShowService;
import com.showtime.theater.TheaterDtos.*;
import com.showtime.theater.TheaterService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Everything a theater owner can do. Each call is scoped to the caller's own theaters in the service layer. */
@RestController
@RequestMapping("/api/owner")
@RequiredArgsConstructor
public class OwnerController {

    private final TheaterService theaters;
    private final ShowService shows;
    private final BookingService bookings;
    private final FoodService food;
    private final OwnerAnalyticsService analytics;

    // theaters and screens

    @GetMapping("/theaters")
    public List<TheaterDto> myTheaters(@AuthenticationPrincipal AuthUser me) {
        return theaters.mine(me.id());
    }

    @PostMapping("/theaters")
    @ResponseStatus(HttpStatus.CREATED)
    public TheaterDto createTheater(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody TheaterRequest r) {
        return theaters.create(me.id(), r);
    }

    @GetMapping("/screens")
    public List<ScreenDto> allScreens(@AuthenticationPrincipal AuthUser me) {
        return theaters.allMyScreens(me.id());
    }

    @GetMapping("/theaters/{id}/screens")
    public List<ScreenDto> screens(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return theaters.screensOfTheater(me.id(), id);
    }

    @PostMapping("/theaters/{id}/screens")
    @ResponseStatus(HttpStatus.CREATED)
    public ScreenDto addScreen(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                               @Valid @RequestBody ScreenRequest r) {
        return theaters.addScreen(me.id(), id, r);
    }

    // shows

    @GetMapping("/shows")
    public PageResponse<OwnerShowDto> myShows(@AuthenticationPrincipal AuthUser me,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        return analytics.shows(me.id(), page, size);
    }

    @PostMapping("/shows")
    @ResponseStatus(HttpStatus.CREATED)
    public ShowDto createShow(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody ShowRequest r) {
        return shows.create(me.id(), r);
    }

    @PostMapping("/shows/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelShow(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        shows.cancel(me.id(), id);
    }

    // snack menu

    @GetMapping("/theaters/{id}/food")
    public List<FoodDto> menu(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return food.listForOwner(me.id(), id);
    }

    @PostMapping("/theaters/{id}/food")
    @ResponseStatus(HttpStatus.CREATED)
    public FoodDto addFood(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                           @Valid @RequestBody FoodRequest r) {
        return food.create(me.id(), id, r);
    }

    @PutMapping("/food/{foodId}")
    public FoodDto updateFood(@AuthenticationPrincipal AuthUser me, @PathVariable Long foodId,
                              @Valid @RequestBody FoodRequest r) {
        return food.update(me.id(), foodId, r);
    }

    @DeleteMapping("/food/{foodId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFood(@AuthenticationPrincipal AuthUser me, @PathVariable Long foodId) {
        food.deactivate(me.id(), foodId);
    }

    // bookings, reports, entry check

    @GetMapping("/bookings")
    public PageResponse<BookingDto> bookings(@AuthenticationPrincipal AuthUser me,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return bookings.forOwner(me.id(), page, size);
    }

    @GetMapping("/analytics/summary")
    public SummaryDto summary(@AuthenticationPrincipal AuthUser me, @RequestParam(defaultValue = "30") int days) {
        return analytics.summary(me.id(), days);
    }

    @PostMapping("/checkin")
    public BookingDto checkIn(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CheckInRequest r) {
        return bookings.checkIn(me.id(), r.reference());
    }
}
