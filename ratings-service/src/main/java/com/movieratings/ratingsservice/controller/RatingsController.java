package com.movieratings.ratingsservice.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.movieratings.ratingsservice.IRatings;
import com.movieratings.ratingsservice.model.RatingsServiceDtos.*;

@RestController
@RequestMapping("/ratings")
public class RatingsController {
    private final IRatings ratings;

    public RatingsController(IRatings ratings) { this.ratings = ratings; }

    /** Create or replace the rating identified by the request's user and movie. */
    @PostMapping
    public RatingResponse saveRating(@Valid @RequestBody RatingRequest request) {
        return ratings.saveRating(request);
    }

    @GetMapping("/users/{userId}/movies/{movieId}")
    public RatingResponse getRating(@PathVariable String userId, @PathVariable String movieId) {
        return ratings.getRating(userId, movieId);
    }

    @GetMapping("/users/{userId}")
    public List<RatingResponse> getUserRatings(@PathVariable String userId) {
        return ratings.getUserRatings(userId);
    }

    @GetMapping("/movies/{movieId}")
    public List<RatingResponse> getMovieRatings(@PathVariable String movieId) {
        return ratings.getMovieRatings(movieId);
    }

    @GetMapping("/movies/{movieId}/summary")
    public MovieRatingSummaryResponse getMovieSummary(@PathVariable String movieId) {
        return ratings.getMovieSummary(movieId);
    }

    @DeleteMapping("/users/{userId}/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRating(@PathVariable String userId, @PathVariable String movieId) {
        ratings.deleteRating(userId, movieId);
    }
}
