package com.movieratings.movieinfoservice.model;

import java.util.List;

public record MovieSearchResponseDTO(int page, int totalPages, int totalResults,
        List<MovieSummaryResponseDTO> results) {}
