package com.showtime.show;

import com.showtime.booking.Booking;
import com.showtime.theater.Seat;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One row per seat per show. This is the unit of concurrency control:
 * a seat is claimed by locking this row, never by checking a list in application memory.
 */
@Entity
@Table(name = "show_seats", uniqueConstraints = @UniqueConstraint(columnNames = {"show_id", "seat_id"}))
@Getter
@Setter
@NoArgsConstructor
public class ShowSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "show_id")
    private Show show;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seat_id")
    private Seat seat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeatStatus status = SeatStatus.AVAILABLE;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Version
    private Long version;

    /** Free, or held by someone whose hold has lapsed (the sweeper may not have run yet). */
    public boolean isAvailableAt(Instant now) {
        return status == SeatStatus.AVAILABLE
                || (status == SeatStatus.LOCKED && lockedUntil != null && !lockedUntil.isAfter(now));
    }

    public SeatStatus effectiveStatus(Instant now) {
        return isAvailableAt(now) ? SeatStatus.AVAILABLE : status;
    }

    public void lock(Booking owner, Instant until) {
        this.status = SeatStatus.LOCKED;
        this.booking = owner;
        this.lockedUntil = until;
    }

    public void confirm() {
        this.status = SeatStatus.BOOKED;
        this.lockedUntil = null;
    }

    public void release() {
        this.status = SeatStatus.AVAILABLE;
        this.booking = null;
        this.lockedUntil = null;
    }
}
