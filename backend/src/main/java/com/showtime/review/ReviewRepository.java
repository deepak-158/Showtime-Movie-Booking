package com.showtime.review;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    @EntityGraph(attributePaths = "user")
    Page<Review> findByMovieId(Long movieId, Pageable pageable);

    Optional<Review> findByMovieIdAndUserId(Long movieId, Long userId);

    /** One row: [average, count]. */
    @Query("select coalesce(avg(r.rating), 0), count(r) from Review r where r.movie.id = :movieId")
    List<Object[]> aggregate(Long movieId);
}
