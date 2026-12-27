package com.movieratings.movieinfoservice.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.movieratings.movieinfoservice.IMovieInfo;
import com.movieratings.movieinfoservice.model.*;

@RestController
@RequestMapping("/movie-info")
public class MovieInfoController {
    private final IMovieInfo movieInfo;

    public MovieInfoController(IMovieInfo movieInfo) { this.movieInfo = movieInfo; }

    @GetMapping("/movies/search")
    public MovieSearchResponseDTO searchMovies(@Valid @ModelAttribute MediaSearchRequestDTO request) {
        return movieInfo.searchMovies(request);
    }

    @GetMapping("/movies/{movieId}")
    public MovieDetailsResponseDTO getMovie(@PathVariable String movieId) { return movieInfo.getMovie(movieId); }

    @GetMapping("/media/search")
    public MediaSearchResponseDTO searchMedia(@Valid @ModelAttribute MediaSearchRequestDTO request) {
        return movieInfo.searchMedia(request);
    }

    @GetMapping("/media/{mediaId}")
    public MediaDetailsResponseDTO mediaFromId(@PathVariable String mediaId) { return movieInfo.mediaFromId(mediaId); }

    @GetMapping("/media/{mediaType}/{mediaId}")
    public MediaDetailsResponseDTO typedMedia(@PathVariable String mediaType, @PathVariable String mediaId) {
        return movieInfo.mediaFromId(mediaType, mediaId);
    }

    @GetMapping("/media/{mediaId}/exists")
    public MediaExistsResponseDTO mediaExists(@PathVariable String mediaId) { return movieInfo.mediaExists(mediaId); }
}
