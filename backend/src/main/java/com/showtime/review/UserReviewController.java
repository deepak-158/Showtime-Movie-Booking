package com.showtime.review;

import com.showtime.review.ReviewDtos.MyReviewDto;
import com.showtime.review.ReviewDtos.ReviewDto;
import com.showtime.review.ReviewDtos.ReviewRequest;
import com.showtime.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** A customer's own review of a movie. Protected by the /api/user/** rule. */
@RestController
@RequestMapping("/api/user/reviews/{movieId}")
@RequiredArgsConstructor
public class UserReviewController {

    private final ReviewService reviews;

    @GetMapping
    public MyReviewDto mine(@AuthenticationPrincipal AuthUser me, @PathVariable Long movieId) {
        return reviews.mine(me.id(), movieId);
    }

    @PutMapping
    public ReviewDto save(@AuthenticationPrincipal AuthUser me, @PathVariable Long movieId,
                          @Valid @RequestBody ReviewRequest r) {
        return reviews.save(me.id(), movieId, r);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long movieId) {
        reviews.delete(me.id(), movieId);
    }
}
