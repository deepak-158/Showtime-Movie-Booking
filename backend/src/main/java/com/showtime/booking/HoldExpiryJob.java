package com.showtime.booking;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HoldExpiryJob {

    private final BookingService bookings;

    @Scheduled(fixedDelayString = "${app.booking.sweep-interval-ms:30000}")
    public void sweep() {
        bookings.expireStaleHolds();
    }
}
