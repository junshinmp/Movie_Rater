package com.movieratings.movieinfoservice.model;

public record MediaSummaryResponseDTO(String mediaId, String mediaType, String title,
        String overview, String releaseDate, String posterPath, Double voteAverage, Integer voteCount) {}
