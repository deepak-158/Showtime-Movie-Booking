package com.showtime.theater;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class TheaterDtos {
    private TheaterDtos() {}

    public record TheaterRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Size(max = 80) String city,
            @NotBlank @Size(max = 300) String address) {}

    public record TheaterDto(Long id, String name, String city, String address, TheaterStatus status,
                             String ownerName, String ownerEmail) {
        public static TheaterDto from(Theater t) {
            return new TheaterDto(t.getId(), t.getName(), t.getCity(), t.getAddress(), t.getStatus(),
                    t.getOwner().getName(), t.getOwner().getEmail());
        }
    }

    public record ScreenRequest(
            @NotBlank @Size(max = 50) String name,
            @Min(1) @Max(26) int rows,
            @Min(1) @Max(30) int seatsPerRow,
            @Min(0) int premiumRows) {}

    public record ScreenDto(Long id, Long theaterId, String theaterName, String name, int rows, int seatsPerRow,
                            int capacity) {
        public static ScreenDto from(Screen s) {
            return new ScreenDto(s.getId(), s.getTheater().getId(), s.getTheater().getName(), s.getName(),
                    s.getTotalRows(), s.getSeatsPerRow(), s.capacity());
        }
    }
}
