package com.showtime.config;

import com.showtime.admin.AdminService;
import com.showtime.coupon.CouponDtos.CouponRequest;
import com.showtime.coupon.CouponService;
import com.showtime.coupon.DiscountType;
import com.showtime.food.FoodDtos.FoodRequest;
import com.showtime.food.FoodService;
import com.showtime.movie.MovieDtos.MovieDto;
import com.showtime.movie.MovieDtos.MovieRequest;
import com.showtime.movie.MovieRepository;
import com.showtime.movie.MovieService;
import com.showtime.show.ShowDtos.ShowRequest;
import com.showtime.show.ShowService;
import com.showtime.theater.TheaterDtos.ScreenDto;
import com.showtime.theater.TheaterDtos.ScreenRequest;
import com.showtime.theater.TheaterDtos.TheaterDto;
import com.showtime.theater.TheaterDtos.TheaterRequest;
import com.showtime.theater.TheaterService;
import com.showtime.theater.TheaterStatus;
import com.showtime.user.Role;
import com.showtime.user.User;
import com.showtime.user.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Demo data so the app is usable on first run. Goes through the same services as real requests,
 * so it exercises the real rules. Disable with SEED_DEMO=false.
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private final UserRepository users;
    private final MovieRepository movieRepo;
    private final MovieService movies;
    private final TheaterService theaters;
    private final AdminService admin;
    private final ShowService shows;
    private final FoodService food;
    private final CouponService coupons;
    private final PasswordEncoder encoder;
    private final Clock clock;

    @Override
    public void run(ApplicationArguments args) {
        if (movieRepo.count() > 0) {
            return;
        }
        User owner = new User("Asha Verma", "owner@showtime.dev", encoder.encode("Owner@123"), Role.THEATER_OWNER);
        owner.setEmailVerified(true);
        users.save(owner);
        User customer = new User("Rohan Mehta", "user@showtime.dev", encoder.encode("User@123"), Role.USER);
        customer.setEmailVerified(true);
        customer.setPhone("+919800000000");
        users.save(customer);

        List<MovieDto> catalogue = new ArrayList<>();
        catalogue.add(movie("Monsoon Heist", "Thriller", "Hindi", 142, "Four strangers plan one robbery during the heaviest rain the city has seen in decades."));
        catalogue.add(movie("The Last Lighthouse", "Drama", "English", 128, "A retired keeper and a stranded sailor share one winter on a rock that is slowly leaving the map."));
        catalogue.add(movie("Neon Bazaar", "Sci-Fi", "Hindi", 151, "A night market that only appears during power cuts holds the key to the missing hours."));
        catalogue.add(movie("Kaveri Nights", "Romance", "Tamil", 135, "Two ferry operators on opposite banks of a river exchange letters for ten years before meeting."));
        catalogue.add(movie("Paper Tigers", "Comedy", "Hindi", 118, "A failing printing press accidentally becomes the city's most trusted source of rumours."));
        catalogue.add(movie("Orbit Seven", "Sci-Fi", "English", 164, "The crew of a decaying station has six days to decide who gets the last ride home."));

        seedCity(owner.getId(), "Starlight Cinemas", "Indore", "Treasure Road, Vijay Nagar", catalogue, 0);
        seedCity(owner.getId(), "Grand Reel", "Bhopal", "MP Nagar Zone 1", catalogue, 2);
        LocalDate today = LocalDate.now(clock);
        coupons.create(new CouponRequest("FIRST100", "Rs 100 off your tickets", DiscountType.FLAT,
                new BigDecimal("100"), null, new BigDecimal("300"), today, today.plusYears(1), null));
        coupons.create(new CouponRequest("SAVE20", "20% off tickets, up to Rs 150", DiscountType.PERCENT,
                new BigDecimal("20"), new BigDecimal("150"), new BigDecimal("400"), today, today.plusYears(1), 500));
        log.info("Demo data ready. Coupons: FIRST100, SAVE20. Logins: admin@showtime.dev / Admin@123, owner@showtime.dev / Owner@123, user@showtime.dev / User@123");
    }

    private MovieDto movie(String title, String genre, String language, int minutes, String description) {
        return movies.create(new MovieRequest(title, description, minutes, language, genre,
                LocalDate.now(clock).minusDays(7), null));
    }

    private void seedCity(Long ownerId, String name, String city, String address, List<MovieDto> catalogue, int offset) {
        TheaterDto theater = theaters.create(ownerId, new TheaterRequest(name, city, address));
        admin.reviewTheater(theater.id(), TheaterStatus.APPROVED);
        food.create(ownerId, theater.id(), new FoodRequest("Salted popcorn (regular)", "Fresh and hot", new BigDecimal("180"), true, null));
        food.create(ownerId, theater.id(), new FoodRequest("Caramel popcorn (large)", "Sweet and crunchy", new BigDecimal("260"), true, null));
        food.create(ownerId, theater.id(), new FoodRequest("Masala fries", "With peri peri dust", new BigDecimal("150"), true, null));
        food.create(ownerId, theater.id(), new FoodRequest("Chicken nuggets", "Six pieces with dip", new BigDecimal("220"), false, null));
        food.create(ownerId, theater.id(), new FoodRequest("Cold coffee", "350 ml", new BigDecimal("140"), true, null));
        food.create(ownerId, theater.id(), new FoodRequest("Soft drink", "500 ml", new BigDecimal("90"), true, null));
        ScreenDto s1 = theaters.addScreen(ownerId, theater.id(), new ScreenRequest("Screen 1", 8, 12, 2));
        ScreenDto s2 = theaters.addScreen(ownerId, theater.id(), new ScreenRequest("Screen 2", 6, 10, 1));

        LocalTime[] slots = {LocalTime.of(10, 0), LocalTime.of(14, 0), LocalTime.of(18, 30), LocalTime.of(22, 0)};
        LocalDateTime now = LocalDateTime.now(clock);
        int pick = offset;
        for (int day = 0; day < 4; day++) {
            for (LocalTime slot : slots) {
                LocalDateTime start = LocalDate.now(clock).plusDays(day).atTime(slot);
                if (!start.isAfter(now)) {
                    continue;
                }
                shows.create(ownerId, new ShowRequest(s1.id(), catalogue.get(pick++ % catalogue.size()).id(), start, new BigDecimal("220")));
                shows.create(ownerId, new ShowRequest(s2.id(), catalogue.get(pick++ % catalogue.size()).id(), start, new BigDecimal("180")));
            }
        }
    }
}
