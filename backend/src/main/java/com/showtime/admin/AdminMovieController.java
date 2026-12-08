package com.showtime.admin;

import com.showtime.common.PageResponse;
import com.showtime.movie.MovieDtos.MovieDto;
import com.showtime.movie.MovieDtos.MovieRequest;
import com.showtime.movie.MovieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/movies")
@RequiredArgsConstructor
public class AdminMovieController {

    private final MovieService movies;

    @GetMapping
    public PageResponse<MovieDto> list(@RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return movies.listAll(q, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovieDto create(@Valid @RequestBody MovieRequest r) {
        return movies.create(r);
    }

    @PutMapping("/{id}")
    public MovieDto update(@PathVariable Long id, @Valid @RequestBody MovieRequest r) {
        return movies.update(id, r);
    }

    @PostMapping(value = "/{id}/poster", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MovieDto uploadPoster(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return movies.uploadPoster(id, file);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable Long id) {
        movies.deactivate(id);
    }
}
