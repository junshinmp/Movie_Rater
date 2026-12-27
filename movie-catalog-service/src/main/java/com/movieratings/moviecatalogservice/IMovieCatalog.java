package com.movieratings.moviecatalogservice;

import com.movieratings.moviecatalogservice.model.*;

public interface IMovieCatalog {
    MovieSearchResponseDTO searchMovies(MovieSearchRequestDTO request);
    MovieDetailsResponseDTO getMovie(String movieId);
    RecentSearchesResponseDTO getRecentSearches(String userId);
    void clearRecentSearches(String userId);
}
