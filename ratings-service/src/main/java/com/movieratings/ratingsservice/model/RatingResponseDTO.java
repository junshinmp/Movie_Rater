package com.movieratings.ratingsservice.model;

/** Rating data returned by the service and controller. */
public record RatingResponseDTO(String movieId, String userId, double rating) {}
