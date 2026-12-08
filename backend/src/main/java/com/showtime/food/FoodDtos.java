package com.showtime.food;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public final class FoodDtos {
    private FoodDtos() {}

    /** "active" is optional: null leaves it unchanged, so the same request can edit or bring back an item. */
    public record FoodRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 200) String description,
            @NotNull @DecimalMin("1.00") BigDecimal price,
            boolean veg,
            Boolean active) {}

    public record FoodDto(Long id, Long theaterId, String name, String description, BigDecimal price, boolean veg,
                          boolean active) {
        public static FoodDto from(FoodItem f) {
            return new FoodDto(f.getId(), f.getTheater().getId(), f.getName(), f.getDescription(), f.getPrice(),
                    f.isVeg(), f.isActive());
        }
    }
}
