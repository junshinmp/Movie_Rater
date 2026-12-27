package com.movieratings.ratingsservice.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.movieratings.ratingsservice.IRatings;
import com.movieratings.ratingsservice.model.*;

@RestController
@RequestMapping("/ratings")
public class RatingsController {
    private final IRatings ratings;

    public RatingsController(IRatings ratings) { this.ratings = ratings; }

    /** Create or replace the rating identified by the request's user and movie. */
    @PostMapping
    public RatingResponseDTO saveRating(@Valid @RequestBody RatingRequestDTO request) {
        return ratings.saveRating(request);
    }

    @GetMapping("/users/{userId}/movies/{movieId}")
    public RatingResponseDTO getRating(@PathVariable String userId, @PathVariable String movieId) {
        return ratings.getRating(userId, movieId);
    }

    @GetMapping("/users/{userId}")
    public List<RatingResponseDTO> getUserRatings(@PathVariable String userId) {
        return ratings.getUserRatings(userId);
    }

    @GetMapping("/movies/{movieId}")
    public List<RatingResponseDTO> getMovieRatings(@PathVariable String movieId) {
        return ratings.getMovieRatings(movieId);
    }

    @GetMapping("/movies/{movieId}/summary")
    public MovieRatingSummaryResponseDTO getMovieSummary(@PathVariable String movieId) {
        return ratings.getMovieSummary(movieId);
    }

    @DeleteMapping("/users/{userId}/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRating(@PathVariable String userId, @PathVariable String movieId) {
        ratings.deleteRating(userId, movieId);
    }
}
