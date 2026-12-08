package com.showtime.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class ReviewDtos {
    private ReviewDtos() {}

    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {}

    /** Only the first name is public. */
    public record ReviewDto(Long id, int rating, String comment, String author, Instant createdAt, Instant updatedAt) {
        public static ReviewDto from(Review r) {
            String full = r.getUser().getName();
            String first = full.contains(" ") ? full.substring(0, full.indexOf(' ')) : full;
            return new ReviewDto(r.getId(), r.getRating(), r.getComment(), first, r.getCreatedAt(), r.getUpdatedAt());
        }
    }

    public record MyReviewDto(boolean canReview, String reason, ReviewDto review) {}
}
