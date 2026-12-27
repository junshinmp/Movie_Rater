package com.movieratings.moviecatalogservice;

import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieDetailsResponse;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchRequest;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchResponse;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.RecentSearchesResponse;

public interface IMovieCatalog {
    /**
     * 
     * @param request
     * @return
     */
    MovieSearchResponse searchMovies(MovieSearchRequest request);

    /**
     * 
     * @param movieId
     * @return
     */
    MovieDetailsResponse getMovie(String movieId);

    /**
     * 
     * @param userId
     * @return
     */
    RecentSearchesResponse getRecentSearches(String userId);

    /**
     * 
     * @param userId
     */
    void clearRecentSearches(String userId);
}
