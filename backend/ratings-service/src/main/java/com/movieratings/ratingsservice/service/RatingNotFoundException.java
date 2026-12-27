package com.movieratings.ratingsservice.service;

public class RatingNotFoundException extends RuntimeException {
    public RatingNotFoundException(String userId, String movieId) {
        super("No rating found for user " + userId + " and movie " + movieId);
    }
}
