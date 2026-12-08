package com.showtime.show;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {

    /**
     * SELECT ... FOR UPDATE. Rows are always locked in id order so two people picking overlapping
     * seats queue up instead of deadlocking.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ss from ShowSeat ss where ss.id in :ids and ss.show.id = :showId order by ss.id")
    List<ShowSeat> lockByIds(Collection<Long> ids, Long showId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ss from ShowSeat ss where ss.booking.id = :bookingId order by ss.id")
    List<ShowSeat> lockByBooking(Long bookingId);

    @Query("select ss from ShowSeat ss join fetch ss.seat st where ss.show.id = :showId order by st.rowLabel, st.seatNumber")
    List<ShowSeat> findSeatMap(Long showId);

    /** Seat inventory for a new show is created in one set-based INSERT, not one row at a time. */
    @Modifying
    @Query(value = """
            INSERT INTO show_seats (show_id, seat_id, status, price, version)
            SELECT CAST(:showId AS bigint), s.id, 'AVAILABLE',
                   CASE WHEN s.seat_type = 'PREMIUM'
                        THEN ROUND(CAST(:basePrice AS numeric) * CAST(:multiplier AS numeric), 2)
                        ELSE CAST(:basePrice AS numeric) END,
                   0
            FROM seats s WHERE s.screen_id = :screenId
            """, nativeQuery = true)
    int createForShow(Long showId, Long screenId, BigDecimal basePrice, BigDecimal multiplier);

    @Query("""
            select ss.show.id, count(ss) from ShowSeat ss
            where ss.show.id in :showIds
              and (ss.status = :available or (ss.status = :locked and ss.lockedUntil < :now))
            group by ss.show.id
            """)
    List<Object[]> countAvailable(Collection<Long> showIds, SeatStatus available, SeatStatus locked, Instant now);

    @Query("""
            select count(ss) from ShowSeat ss
            where ss.show.id = :showId
              and (ss.status = :booked or (ss.status = :locked and ss.lockedUntil > :now))
            """)
    long countActive(Long showId, SeatStatus booked, SeatStatus locked, Instant now);

    /** Sweeper: hand back seats whose hold lapsed. */
    @Modifying
    @Query("""
            update ShowSeat ss
               set ss.status = :available, ss.booking = null, ss.lockedUntil = null
             where ss.status = :locked and ss.lockedUntil < :now
            """)
    int releaseExpired(SeatStatus available, SeatStatus locked, Instant now);

    @Query("select ss.show.id, count(ss) from ShowSeat ss where ss.show.id in :showIds and ss.status = :booked group by ss.show.id")
    List<Object[]> countByShow(Collection<Long> showIds, SeatStatus booked);

    @Query("select distinct ss.show.id from ShowSeat ss where ss.status = :locked and ss.lockedUntil < :now")
    List<Long> findShowIdsWithLapsedHolds(SeatStatus locked, Instant now);
}
