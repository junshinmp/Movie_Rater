package com.movieratings.moviecatalogservice.model;

public record MovieSummaryResponseDTO(String movieId, String title, String overview,
        String releaseDate, String posterPath, Double voteAverage, Integer voteCount) {}
