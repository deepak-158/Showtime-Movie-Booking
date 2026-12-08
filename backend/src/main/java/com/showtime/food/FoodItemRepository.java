package com.showtime.food;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodItemRepository extends JpaRepository<FoodItem, Long> {

    List<FoodItem> findByTheaterIdAndActiveTrueOrderByName(Long theaterId);

    List<FoodItem> findByTheaterIdOrderByName(Long theaterId);
}
