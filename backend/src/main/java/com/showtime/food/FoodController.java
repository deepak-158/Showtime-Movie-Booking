package com.showtime.food;

import com.showtime.food.FoodDtos.FoodDto;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class FoodController {

    private final FoodService food;

    /** Public read: the menu for the theater that hosts this show. */
    @GetMapping("/api/shows/{showId}/food")
    public List<FoodDto> menu(@PathVariable Long showId) {
        return food.menuForShow(showId);
    }
}
