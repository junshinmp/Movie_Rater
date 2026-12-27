package com.movieratings.moviecatalogservice.model;

import java.util.List;

/** Provider ratings use TMDB's 0–10 scale, independent of local user ratings. */
public record MovieDetailsResponseDTO(String movieId, String imdbId, String title,
        String originalTitle, String overview, String tagline, String releaseDate,
        Integer runtimeMinutes, List<String> genres, String originalLanguage,
        String status, String posterPath, String backdropPath, Double voteAverage,
        Integer voteCount, List<CastMemberResponseDTO> cast, List<String> directors) {}
