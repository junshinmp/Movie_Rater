package com.movieratings.moviecatalogservice;

import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.*;

public interface IMovieCatalog {
    MovieSearchResponse searchMovies(MovieSearchRequest request);
    MovieDetailsResponse getMovie(String movieId);
    RecentSearchesResponse getRecentSearches(String userId);
    void clearRecentSearches(String userId);
}
