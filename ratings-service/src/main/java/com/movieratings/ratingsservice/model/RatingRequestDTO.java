package com.movieratings.ratingsservice.model;

import jakarta.validation.constraints.*;

/** Validated input for creating or replacing a user's movie rating. */
public record RatingRequestDTO(
        @NotBlank String movieId,
        @NotBlank String userId,
        @NotNull @DecimalMin("0.0") @DecimalMax("5.0") Double rating) {
    public String getMovieId() { return movieId; }
    public String getUserId() { return userId; }
    public double getRating() { return rating; }
}
