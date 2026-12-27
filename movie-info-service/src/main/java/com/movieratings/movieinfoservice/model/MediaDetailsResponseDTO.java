package com.movieratings.movieinfoservice.model;

import java.util.List;

public record MediaDetailsResponseDTO(String mediaId, String mediaType, String imdbId,
        String title, String originalTitle, String overview, String tagline, String releaseDate,
        Integer runtimeMinutes, List<String> genres, String originalLanguage, String status,
        String posterPath, String backdropPath, Double voteAverage, Integer voteCount,
        List<CastMemberResponseDTO> cast, List<String> directors,
        Integer numberOfSeasons, Integer numberOfEpisodes) {}
