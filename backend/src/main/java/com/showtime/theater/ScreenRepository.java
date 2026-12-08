package com.showtime.theater;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScreenRepository extends JpaRepository<Screen, Long> {

    List<Screen> findByTheaterIdOrderByName(Long theaterId);

    List<Screen> findByTheaterOwnerIdOrderByTheaterIdAscNameAsc(Long ownerId);

    boolean existsByTheaterIdAndName(Long theaterId, String name);
}
