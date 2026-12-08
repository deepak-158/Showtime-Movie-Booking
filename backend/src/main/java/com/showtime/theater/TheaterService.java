package com.showtime.theater;

import com.showtime.common.ApiException;
import com.showtime.theater.TheaterDtos.*;
import com.showtime.user.UserRepository;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TheaterService {

    private final TheaterRepository theaters;
    private final ScreenRepository screens;
    private final SeatRepository seats;
    private final UserRepository users;

    @Transactional
    public TheaterDto create(Long ownerId, TheaterRequest r) {
        Theater t = new Theater();
        t.setName(r.name().trim());
        t.setCity(r.city().trim());
        t.setAddress(r.address().trim());
        t.setOwner(users.getReferenceById(ownerId));
        t.setStatus(TheaterStatus.PENDING);   // nothing is bookable until an admin approves
        return TheaterDto.from(theaters.save(t));
    }

    public List<TheaterDto> mine(Long ownerId) {
        return theaters.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream().map(TheaterDto::from).toList();
    }

    public List<ScreenDto> screensOfTheater(Long ownerId, Long theaterId) {
        requireOwned(theaterId, ownerId);
        return screens.findByTheaterIdOrderByName(theaterId).stream().map(ScreenDto::from).toList();
    }

    public List<ScreenDto> allMyScreens(Long ownerId) {
        return screens.findByTheaterOwnerIdOrderByTheaterIdAscNameAsc(ownerId).stream().map(ScreenDto::from).toList();
    }

    /** Creating a screen also generates its physical seat layout (rows A, B, C... with the back rows premium). */
    @Transactional
    public ScreenDto addScreen(Long ownerId, Long theaterId, ScreenRequest r) {
        Theater theater = requireOwned(theaterId, ownerId);
        if (theater.getStatus() != TheaterStatus.APPROVED) {
            throw ApiException.conflict("You can add screens once the theater is approved");
        }
        if (r.premiumRows() > r.rows()) {
            throw ApiException.badRequest("Premium rows cannot exceed the total number of rows");
        }
        String name = r.name().trim();
        if (screens.existsByTheaterIdAndName(theaterId, name)) {
            throw ApiException.conflict("This theater already has a screen called " + name);
        }
        Screen screen = new Screen();
        screen.setTheater(theater);
        screen.setName(name);
        screen.setTotalRows(r.rows());
        screen.setSeatsPerRow(r.seatsPerRow());
        screens.save(screen);

        List<Seat> layout = new ArrayList<>(screen.capacity());
        for (int i = 0; i < r.rows(); i++) {
            String label = String.valueOf((char) ('A' + i));
            SeatType type = i >= r.rows() - r.premiumRows() ? SeatType.PREMIUM : SeatType.REGULAR;
            for (int n = 1; n <= r.seatsPerRow(); n++) {
                layout.add(new Seat(screen, label, n, type));
            }
        }
        seats.saveAll(layout);
        return ScreenDto.from(screen);
    }

    public Theater requireOwned(Long theaterId, Long ownerId) {
        Theater t = theaters.findById(theaterId).orElseThrow(() -> ApiException.notFound("Theater not found"));
        if (!t.getOwner().getId().equals(ownerId)) {
            throw ApiException.forbidden("This theater belongs to another owner");
        }
        return t;
    }
}
