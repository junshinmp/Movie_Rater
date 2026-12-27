package com.movieratings.moviecatalogservice.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.movieratings.moviecatalogservice.IMovieCatalog;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieDetailsResponse;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchRequest;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchResponse;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.RecentSearchesResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/catalog")
public class MovieCatalogController implements IMovieCatalog {
    private final IMovieCatalog catalog;

    public MovieCatalogController(IMovieCatalog catalog) { this.catalog = catalog; }

    @Override
    @GetMapping("/search")
    public MovieSearchResponse searchMovies(@Valid @ModelAttribute MovieSearchRequest request) {
        return catalog.searchMovies(request);
    }

    @Override
    @GetMapping("/movies/{movieId}")
    public MovieDetailsResponse getMovie(@PathVariable String movieId) {
        return catalog.getMovie(movieId);
    }

    @Override
    @GetMapping("/users/{userId}/searches/recent")
    public RecentSearchesResponse getRecentSearches(@PathVariable String userId) {
        return catalog.getRecentSearches(userId);
    }

    @Override
    @DeleteMapping("/users/{userId}/searches/recent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearRecentSearches(@PathVariable String userId) {
        catalog.clearRecentSearches(userId);
    }
}
