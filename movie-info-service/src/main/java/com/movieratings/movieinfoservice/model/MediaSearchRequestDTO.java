package com.movieratings.movieinfoservice.model;

import jakarta.validation.constraints.*;

public record MediaSearchRequestDTO(@NotBlank @Size(max = 200) String query,
        @Min(1) @Max(500) Integer page) {
    public MediaSearchRequestDTO { if (page == null) page = 1; }
}
