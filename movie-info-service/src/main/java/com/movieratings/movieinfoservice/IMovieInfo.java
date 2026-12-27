package com.movieratings.movieinfoservice;

import com.movieratings.movieinfoservice.model.*;

public interface IMovieInfo {
    MovieSearchResponseDTO searchMovies(MediaSearchRequestDTO request);
    MovieDetailsResponseDTO getMovie(String movieId);
    MediaSearchResponseDTO searchMedia(MediaSearchRequestDTO request);
    MediaDetailsResponseDTO mediaFromId(String mediaId);
    MediaDetailsResponseDTO mediaFromId(String mediaType, String mediaId);
    MediaExistsResponseDTO mediaExists(String mediaId);
}
