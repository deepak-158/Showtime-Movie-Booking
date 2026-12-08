package com.showtime.movie;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class MovieDtos {
    private MovieDtos() {}

    public record MovieRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            @Min(30) @Max(400) int durationMinutes,
            @Size(max = 40) String language,
            @Size(max = 80) String genre,
            LocalDate releaseDate,
            @Size(max = 500) String posterUrl) {}

    public record MovieDto(Long id, String title, String description, int durationMinutes, String language,
                           String genre, LocalDate releaseDate, String posterUrl, boolean active,
                           BigDecimal ratingAverage, int ratingCount) {
        public static MovieDto from(Movie m) {
            return new MovieDto(m.getId(), m.getTitle(), m.getDescription(), m.getDurationMinutes(),
                    m.getLanguage(), m.getGenre(), m.getReleaseDate(), m.getPosterUrl(), m.isActive(),
                    m.getRatingAverage(), m.getRatingCount());
        }
    }
}
