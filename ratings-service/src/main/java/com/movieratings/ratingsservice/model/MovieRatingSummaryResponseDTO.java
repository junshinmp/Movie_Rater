package com.movieratings.ratingsservice.model;

/** An unrated movie has a count of zero and a null average. */
public record MovieRatingSummaryResponseDTO(String movieId, long count, Double averageRating) {}
