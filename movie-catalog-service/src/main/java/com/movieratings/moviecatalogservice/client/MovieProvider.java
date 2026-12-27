package com.movieratings.moviecatalogservice.client;

import com.movieratings.moviecatalogservice.model.*;

public interface MovieProvider {
    MovieSearchResponseDTO search(String query, int page);
    MovieDetailsResponseDTO movie(String movieId);
}
