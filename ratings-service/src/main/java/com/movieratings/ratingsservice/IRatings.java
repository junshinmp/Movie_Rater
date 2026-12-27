package com.movieratings.ratingsservice;

import java.util.List;
import com.movieratings.ratingsservice.model.RatingsServiceDtos.RatingRequest;
import com.movieratings.ratingsservice.model.RatingsServiceDtos.RatingResponse;
import com.movieratings.ratingsservice.model.RatingsServiceDtos.MovieRatingSummaryResponse;

public interface IRatings {
    RatingResponse saveRating(RatingRequest request);
    RatingResponse getRating(String userId, String movieId);
    List<RatingResponse> getUserRatings(String userId);
    List<RatingResponse> getMovieRatings(String movieId);
    MovieRatingSummaryResponse getMovieSummary(String movieId);
    void deleteRating(String userId, String movieId);
}
