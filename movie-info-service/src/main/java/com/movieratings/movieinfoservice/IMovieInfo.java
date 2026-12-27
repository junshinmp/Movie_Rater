package com.movieratings.movieinfoservice;

import com.movieratings.movieinfoservice.model.MovieInfoServiceDtos.*;

/**
 * Movie metadata operations accepting only search criteria and media identifiers.
 * Implementations resolve provider URIs and credentials; callers never supply URLs.
 */
public interface IMovieInfo {
    MovieSearchResponse searchMovies(MediaSearchRequest request);
    MovieDetailsResponse getMovie(String movieId);
    MediaSearchResponse searchMedia(MediaSearchRequest request);
    MediaDetailsResponse mediaFromId(String mediaId);
    MediaDetailsResponse mediaFromId(String mediaType, String mediaId);
    MediaExistsResponse mediaExists(String mediaId);
}
