package com.movieratings.moviecatalogservice.service;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import com.movieratings.moviecatalogservice.IMovieCatalog;
import com.movieratings.moviecatalogservice.cache.CatalogCache;
import com.movieratings.moviecatalogservice.client.MovieProvider;
import com.movieratings.moviecatalogservice.config.CatalogProperties;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieDetailsResponse;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchRequest;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchResponse;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.RecentSearchesResponse;

@Service
@Primary
public class MovieCatalogService implements IMovieCatalog {
    private final MovieProvider provider;
    private final CatalogCache cache;
    private final CatalogProperties properties;

    public MovieCatalogService(MovieProvider provider, CatalogCache cache, CatalogProperties properties) {
        this.provider = provider;
        this.cache = cache;
        this.properties = properties;
    }

    @Override
    public MovieSearchResponse searchMovies(MovieSearchRequest request) {
        if (request == null) throw new IllegalArgumentException("Search request is required");
        validateText(request.query(), "query", 200);
        validateText(request.userId(), "userId", 128);
        if (request.page() < 1 || request.page() > 500) throw new IllegalArgumentException("page must be between 1 and 500");
        String query = CatalogCache.normalizeQuery(request.query());
        String key = CatalogCache.searchKey(query, request.page());
        MovieSearchResponse response = cache.get(key, MovieSearchResponse.class);
        if (response == null) {
            response = provider.search(query, request.page());
            cache.put(key, response, properties.searchTtl());
        }
        cache.remember(request.userId(), query);
        return response;
    }

    @Override
    public MovieDetailsResponse getMovie(String movieId) {
        if (movieId == null || !movieId.matches("[1-9][0-9]{0,9}"))
            throw new IllegalArgumentException("movieId must be a positive TMDB integer ID");
        try {
            Integer.valueOf(movieId);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("movieId must be a positive TMDB integer ID");
        }
        String key = CatalogCache.movieKey(movieId);
        MovieDetailsResponse response = cache.get(key, MovieDetailsResponse.class);
        if (response == null) {
            response = provider.movie(movieId);
            cache.put(key, response, properties.movieTtl());
        }
        return response;
    }

    @Override
    public RecentSearchesResponse getRecentSearches(String userId) {
        validateText(userId, "userId", 128);
        return new RecentSearchesResponse(userId, cache.recent(userId));
    }

    @Override
    public void clearRecentSearches(String userId) {
        validateText(userId, "userId", 128);
        cache.clear(userId);
    }

    private static void validateText(String value, String name, int maximum) {
        if (value == null || value.isBlank() || value.length() > maximum)
            throw new IllegalArgumentException(name + " must be nonblank and at most " + maximum + " characters");
    }
}
