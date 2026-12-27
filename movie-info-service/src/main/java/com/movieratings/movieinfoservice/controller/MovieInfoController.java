package com.movieratings.movieinfoservice.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.movieratings.movieinfoservice.IMovieInfo;
import com.movieratings.movieinfoservice.model.MovieInfoServiceDtos.*;

@RestController
@RequestMapping("/movie-info")
public class MovieInfoController implements IMovieInfo {
    private final IMovieInfo movieInfo;

    public MovieInfoController(IMovieInfo movieInfo) { this.movieInfo = movieInfo; }

    @Override
    @GetMapping("/movies/search")
    public MovieSearchResponse searchMovies(@Valid @ModelAttribute MediaSearchRequest request) {
        return movieInfo.searchMovies(request);
    }

    @Override
    @GetMapping("/movies/{movieId}")
    public MovieDetailsResponse getMovie(@PathVariable String movieId) { return movieInfo.getMovie(movieId); }

    @Override
    @GetMapping("/media/search")
    public MediaSearchResponse searchMedia(@Valid @ModelAttribute MediaSearchRequest request) {
        return movieInfo.searchMedia(request);
    }

    @Override
    @GetMapping("/media/{mediaId}")
    public MediaDetailsResponse mediaFromId(@PathVariable String mediaId) { return movieInfo.mediaFromId(mediaId); }

    @Override
    @GetMapping("/media/{mediaType}/{mediaId}")
    public MediaDetailsResponse mediaFromId(@PathVariable String mediaType, @PathVariable String mediaId) {
        return movieInfo.mediaFromId(mediaType, mediaId);
    }

    @Override
    @GetMapping("/media/{mediaId}/exists")
    public MediaExistsResponse mediaExists(@PathVariable String mediaId) { return movieInfo.mediaExists(mediaId); }
}
