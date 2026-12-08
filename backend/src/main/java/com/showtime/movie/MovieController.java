package com.showtime.movie;

import com.showtime.common.PageResponse;
import com.showtime.movie.MovieDtos.MovieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
public class MovieController {

    private final MovieService movies;

    @GetMapping
    public PageResponse<MovieDto> search(@RequestParam(required = false) String q,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return movies.search(q, page, size);
    }

    @GetMapping("/{id}")
    public MovieDto get(@PathVariable Long id) {
        return movies.get(id);
    }
}
