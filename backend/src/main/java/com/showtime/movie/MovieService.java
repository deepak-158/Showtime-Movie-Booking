package com.showtime.movie;

import com.showtime.common.ApiException;
import com.showtime.common.PageResponse;
import com.showtime.movie.MovieDtos.MovieDto;
import com.showtime.movie.MovieDtos.MovieRequest;
import com.showtime.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MovieService {

    private static final String POSTER_PREFIX = "/api/posters/";

    private final MovieRepository movies;
    private final FileStorage storage;

    public PageResponse<MovieDto> search(String q, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Direction.DESC, "releaseDate", "id"));
        return PageResponse.of(movies.findByActiveTrueAndTitleContainingIgnoreCase(clean(q), pageable)
                .map(MovieDto::from));
    }

    public MovieDto get(Long id) {
        return movies.findById(id).filter(Movie::isActive).map(MovieDto::from)
                .orElseThrow(() -> ApiException.notFound("Movie not found"));
    }

    /** Admin view: includes removed movies. */
    public PageResponse<MovieDto> listAll(String q, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.of(movies.findByTitleContainingIgnoreCase(clean(q), pageable).map(MovieDto::from));
    }

    @Transactional
    public MovieDto create(MovieRequest r) {
        Movie m = new Movie();
        apply(m, r);
        return MovieDto.from(movies.save(m));
    }

    @Transactional
    public MovieDto update(Long id, MovieRequest r) {
        Movie m = movies.findById(id).orElseThrow(() -> ApiException.notFound("Movie not found"));
        apply(m, r);
        return MovieDto.from(m);
    }

    /** Soft delete: past bookings and shows keep pointing at a real row. */
    @Transactional
    public void deactivate(Long id) {
        Movie m = movies.findById(id).orElseThrow(() -> ApiException.notFound("Movie not found"));
        m.setActive(false);
    }

    @Transactional
    public MovieDto uploadPoster(Long id, MultipartFile file) {
        Movie m = movies.findById(id).orElseThrow(() -> ApiException.notFound("Movie not found"));
        String stored = storage.saveImage(file);
        String previous = m.getPosterUrl();
        m.setPosterUrl(POSTER_PREFIX + stored);
        if (previous != null && previous.startsWith(POSTER_PREFIX)) {
            storage.delete(previous.substring(POSTER_PREFIX.length()));
        }
        return MovieDto.from(m);
    }

    private void apply(Movie m, MovieRequest r) {
        m.setTitle(r.title().trim());
        m.setDescription(r.description());
        m.setDurationMinutes(r.durationMinutes());
        m.setLanguage(r.language());
        m.setGenre(r.genre());
        m.setReleaseDate(r.releaseDate());
        // A poster URL typed by hand replaces the field; uploads go through uploadPoster.
        if (r.posterUrl() != null && !r.posterUrl().isBlank()) {
            m.setPosterUrl(r.posterUrl().trim());
        } else if (m.getPosterUrl() == null || !m.getPosterUrl().startsWith(POSTER_PREFIX)) {
            m.setPosterUrl(null);
        }
    }

    private static String clean(String q) {
        return q == null ? "" : q.trim();
    }
}
