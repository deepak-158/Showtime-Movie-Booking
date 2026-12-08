package com.showtime.show;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ShowRepository extends JpaRepository<Show, Long> {

    @Query("""
            select s from Show s
              join fetch s.movie m
              join fetch s.screen sc
              join fetch sc.theater t
            where m.id = :movieId
              and lower(t.city) = lower(:city)
              and s.status = :status
              and s.startTime >= :from and s.startTime < :to
            order by t.name, s.startTime
            """)
    List<Show> search(Long movieId, String city, LocalDateTime from, LocalDateTime to, ShowStatus status);

    @Query(value = """
            select s from Show s
              join fetch s.movie m
              join fetch s.screen sc
              join fetch sc.theater t
            where t.owner.id = :ownerId
            order by s.startTime desc
            """,
            countQuery = "select count(s) from Show s where s.screen.theater.owner.id = :ownerId")
    Page<Show> findByOwner(Long ownerId, Pageable pageable);

    @Query("""
            select count(s) > 0 from Show s
            where s.screen.id = :screenId and s.status = :status
              and s.startTime < :end and s.endTime > :start
            """)
    boolean existsOverlap(Long screenId, ShowStatus status, LocalDateTime start, LocalDateTime end);
}
