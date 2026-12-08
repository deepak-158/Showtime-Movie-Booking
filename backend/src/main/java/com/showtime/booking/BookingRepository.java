package com.showtime.booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByIdAndUserId(Long id, Long userId);

    @Query("""
            select b from Booking b
              join fetch b.user
              join fetch b.show sh
              join fetch sh.movie
              join fetch sh.screen sc
              join fetch sc.theater
            where b.user.id = :userId
            order by b.createdAt desc
            """)
    List<Booking> findForUser(Long userId);

    @Query(value = """
            select b from Booking b
              join fetch b.user
              join fetch b.show sh
              join fetch sh.movie
              join fetch sh.screen sc
              join fetch sc.theater t
            where t.owner.id = :ownerId and b.status = :status
            order by b.createdAt desc
            """,
            countQuery = "select count(b) from Booking b where b.show.screen.theater.owner.id = :ownerId and b.status = :status")
    Page<Booking> findForOwner(Long ownerId, BookingStatus status, Pageable pageable);

    @Query("""
            select b from Booking b
              join fetch b.user
              join fetch b.show sh
              join fetch sh.movie
              join fetch sh.screen sc
              join fetch sc.theater t
            where b.reference = :reference and t.owner.id = :ownerId
            """)
    Optional<Booking> findByReferenceForOwner(String reference, Long ownerId);

    @Query("""
            select new com.showtime.booking.AnalyticsRow(b.createdAt, b.totalAmount, b.foodAmount, b.discountAmount,
                                                         b.seatLabels, m.title, t.name)
            from Booking b
              join b.show sh
              join sh.movie m
              join sh.screen sc
              join sc.theater t
            where t.owner.id = :ownerId and b.status = :status and b.createdAt >= :from and b.createdAt < :to
            """)
    List<AnalyticsRow> analyticsRows(Long ownerId, BookingStatus status, Instant from, Instant to);

    @Query("select b.show.id, coalesce(sum(b.totalAmount), 0) from Booking b where b.show.id in :showIds and b.status = :status group by b.show.id")
    List<Object[]> revenueByShow(Collection<Long> showIds, BookingStatus status);

    @Query("select count(b) > 0 from Booking b where b.user.id = :userId and b.show.movie.id = :movieId and b.status = :status and b.show.startTime <= :cutoff")
    boolean hasTicket(Long userId, Long movieId, BookingStatus status, LocalDateTime cutoff);

    long countByStatus(BookingStatus status);

    @Query("select coalesce(sum(b.totalAmount), 0) from Booking b where b.status = :status")
    BigDecimal revenue(BookingStatus status);

    @Modifying
    @Query("update Booking b set b.status = :expired where b.status = :pending and b.expiresAt < :now")
    int expirePending(BookingStatus pending, BookingStatus expired, Instant now);
}
