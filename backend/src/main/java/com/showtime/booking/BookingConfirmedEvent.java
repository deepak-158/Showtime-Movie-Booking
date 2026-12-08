package com.showtime.booking;

import com.showtime.booking.BookingDtos.BookingDto;

/** Carries everything listeners need, because they run after the transaction has closed. */
public record BookingConfirmedEvent(BookingDto booking, String customerEmail, String customerPhone) {
}
