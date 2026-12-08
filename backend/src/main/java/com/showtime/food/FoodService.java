package com.showtime.food;

import com.showtime.common.ApiException;
import com.showtime.food.FoodDtos.FoodDto;
import com.showtime.food.FoodDtos.FoodRequest;
import com.showtime.show.Show;
import com.showtime.show.ShowRepository;
import com.showtime.theater.Theater;
import com.showtime.theater.TheaterService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FoodService {

    private final FoodItemRepository items;
    private final TheaterService theaters;
    private final ShowRepository shows;

    /** What a customer can order for a show: the active menu of the theater hosting it. */
    public List<FoodDto> menuForShow(Long showId) {
        Show show = shows.findById(showId).orElseThrow(() -> ApiException.notFound("Show not found"));
        Long theaterId = show.getScreen().getTheater().getId();
        return items.findByTheaterIdAndActiveTrueOrderByName(theaterId).stream().map(FoodDto::from).toList();
    }

    public List<FoodDto> listForOwner(Long ownerId, Long theaterId) {
        theaters.requireOwned(theaterId, ownerId);
        return items.findByTheaterIdOrderByName(theaterId).stream().map(FoodDto::from).toList();
    }

    @Transactional
    public FoodDto create(Long ownerId, Long theaterId, FoodRequest r) {
        Theater theater = theaters.requireOwned(theaterId, ownerId);
        FoodItem item = new FoodItem();
        item.setTheater(theater);
        apply(item, r);
        return FoodDto.from(items.save(item));
    }

    @Transactional
    public FoodDto update(Long ownerId, Long foodId, FoodRequest r) {
        FoodItem item = owned(ownerId, foodId);
        apply(item, r);
        return FoodDto.from(item);
    }

    /** Soft delete, because past bookings keep their own copy of name and price. */
    @Transactional
    public void deactivate(Long ownerId, Long foodId) {
        owned(ownerId, foodId).setActive(false);
    }

    private FoodItem owned(Long ownerId, Long foodId) {
        FoodItem item = items.findById(foodId).orElseThrow(() -> ApiException.notFound("Menu item not found"));
        if (!item.getTheater().getOwner().getId().equals(ownerId)) {
            throw ApiException.forbidden("This menu item belongs to another owner");
        }
        return item;
    }

    private void apply(FoodItem item, FoodRequest r) {
        item.setName(r.name().trim());
        item.setDescription(r.description());
        item.setPrice(r.price());
        item.setVeg(r.veg());
        if (r.active() != null) {
            item.setActive(r.active());
        }
    }
}
