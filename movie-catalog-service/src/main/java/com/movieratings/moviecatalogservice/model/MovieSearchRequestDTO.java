package com.movieratings.moviecatalogservice.model;

import jakarta.validation.constraints.*;

public record MovieSearchRequestDTO(
        @NotBlank @Size(max = 200) String query,
        @Min(1) @Max(500) Integer page,
        @NotBlank @Size(max = 128) String userId) {
    public MovieSearchRequestDTO { if (page == null) page = 1; }
}
