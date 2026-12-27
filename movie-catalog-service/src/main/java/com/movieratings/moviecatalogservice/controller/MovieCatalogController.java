package com.movieratings.moviecatalogservice.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.movieratings.moviecatalogservice.IMovieCatalog;
import com.movieratings.moviecatalogservice.model.*;

@RestController
@RequestMapping("/catalog")
public class MovieCatalogController {
    private final IMovieCatalog catalog;

    public MovieCatalogController(IMovieCatalog catalog) { this.catalog = catalog; }

    @GetMapping("/search")
    public MovieSearchResponseDTO search(@Valid @ModelAttribute MovieSearchRequestDTO request) {
        return catalog.searchMovies(request);
    }

    @GetMapping("/movies/{movieId}")
    public MovieDetailsResponseDTO movie(@PathVariable String movieId) { return catalog.getMovie(movieId); }

    @GetMapping("/users/{userId}/searches/recent")
    public RecentSearchesResponseDTO recent(@PathVariable String userId) { return catalog.getRecentSearches(userId); }

    @DeleteMapping("/users/{userId}/searches/recent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@PathVariable String userId) { catalog.clearRecentSearches(userId); }
}
