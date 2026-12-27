package com.movieratings.ratingsservice.model;

import jakarta.validation.constraints.*;

/** Request and response DTOs for ratings-service. */
public final class RatingsServiceDtos {
    private RatingsServiceDtos() {}

    /** An unrated movie has a count of zero and a null average. */
    public record MovieRatingSummaryResponse(String movieId, long count, Double averageRating) {}

    /** Validated input for creating or replacing a user's movie rating. */
    public record RatingRequest(
            @NotBlank String movieId,
            @NotBlank String userId,
            @NotNull @DecimalMin("0.0") @DecimalMax("5.0") Double rating) {
        public String getMovieId() { return movieId; }
        public String getUserId() { return userId; }
        public double getRating() { return rating; }
    }

    /** Rating data returned by the service and controller. */
    public record RatingResponse(String movieId, String userId, double rating) {}
}
