package com.movieratings.moviecatalogservice.client;

import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.*;

public interface MovieProvider {
    MovieSearchResponse search(String query, int page);
    MovieDetailsResponse movie(String movieId);
}
