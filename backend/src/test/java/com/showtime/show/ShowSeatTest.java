package com.showtime.show;

import static org.junit.jupiter.api.Assertions.*;

import com.showtime.booking.Booking;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ShowSeatTest {

    private final Instant now = Instant.parse("2026-12-08T10:00:00Z");

    @Test
    void freshSeatIsAvailable() {
        assertTrue(new ShowSeat().isAvailableAt(now));
    }

    @Test
    void activeHoldBlocksOthers() {
        ShowSeat seat = new ShowSeat();
        seat.lock(new Booking(), now.plusSeconds(120));
        assertFalse(seat.isAvailableAt(now));
        assertEquals(SeatStatus.LOCKED, seat.effectiveStatus(now));
    }

    @Test
    void lapsedHoldCanBeTakenAgain() {
        ShowSeat seat = new ShowSeat();
        seat.lock(new Booking(), now.minusSeconds(1));
        assertTrue(seat.isAvailableAt(now));
        assertEquals(SeatStatus.AVAILABLE, seat.effectiveStatus(now));
    }

    @Test
    void bookedSeatStaysBookedAndReleaseResetsIt() {
        ShowSeat seat = new ShowSeat();
        seat.lock(new Booking(), now.plusSeconds(120));
        seat.confirm();
        assertFalse(seat.isAvailableAt(now.plusSeconds(3600)));
        seat.release();
        assertTrue(seat.isAvailableAt(now));
        assertNull(seat.getBooking());
    }
}
