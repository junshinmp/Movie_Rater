package com.movieratings.movieinfoservice;

import com.movieratings.movieinfoservice.model.MovieInfoServiceDtos.*;

public interface IMovieInfo {
    MovieSearchResponse searchMovies(MediaSearchRequest request);
    MovieDetailsResponse getMovie(String movieId);
    MediaSearchResponse searchMedia(MediaSearchRequest request);
    MediaDetailsResponse mediaFromId(String mediaId);
    MediaDetailsResponse mediaFromId(String mediaType, String mediaId);
    MediaExistsResponse mediaExists(String mediaId);
}
