package com.movieratings.ratingsservice;

import java.util.List;
import com.movieratings.ratingsservice.model.RatingRequestDTO;
import com.movieratings.ratingsservice.model.RatingResponseDTO;
import com.movieratings.ratingsservice.model.MovieRatingSummaryResponseDTO;

public interface IRatings {
    RatingResponseDTO saveRating(RatingRequestDTO request);
    RatingResponseDTO getRating(String userId, String movieId);
    List<RatingResponseDTO> getUserRatings(String userId);
    List<RatingResponseDTO> getMovieRatings(String movieId);
    MovieRatingSummaryResponseDTO getMovieSummary(String movieId);
    void deleteRating(String userId, String movieId);
}
