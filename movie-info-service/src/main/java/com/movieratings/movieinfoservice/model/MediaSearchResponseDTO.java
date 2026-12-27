package com.movieratings.movieinfoservice.model;

import java.util.List;

/** Movies and TV shows from multi-search; pagination counts are TMDB's unfiltered counts. */
public record MediaSearchResponseDTO(int page, int totalPages, int totalResults,
        List<MediaSummaryResponseDTO> results) {}
