package com.showtime.theater;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TheaterRepository extends JpaRepository<Theater, Long> {

    List<Theater> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<Theater> findByStatusOrderByCreatedAtDesc(TheaterStatus status);

    @EntityGraph(attributePaths = "owner")
    Page<Theater> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = "owner")
    Page<Theater> findByStatus(TheaterStatus status, Pageable pageable);

    long countByStatus(TheaterStatus status);

    @Query("select distinct t.city from Theater t where t.status = :status order by t.city")
    List<String> findCitiesByStatus(TheaterStatus status);
}
