package com.showtime.review;

import com.showtime.common.PageResponse;
import com.showtime.review.ReviewDtos.ReviewDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** Public: anyone can read reviews. */
@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviews;

    @GetMapping("/api/movies/{movieId}/reviews")
    public PageResponse<ReviewDto> list(@PathVariable Long movieId,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "5") int size) {
        return reviews.list(movieId, page, size);
    }
}
