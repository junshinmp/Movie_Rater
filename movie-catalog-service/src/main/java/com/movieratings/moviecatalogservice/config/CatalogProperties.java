package com.movieratings.moviecatalogservice.config;

import java.time.Duration;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("catalog")
public record CatalogProperties(
        @NotBlank String movieInfoBaseUrl,
        @NotNull Duration searchTtl, @NotNull Duration movieTtl,
        @Min(1) @Max(100) int recentSearchLimit, @NotNull Duration recentSearchTtl) {
    public CatalogProperties {
        if (searchTtl != null && (searchTtl.isNegative() || searchTtl.isZero())
                || movieTtl != null && (movieTtl.isNegative() || movieTtl.isZero())
                || recentSearchTtl != null && recentSearchTtl.toSeconds() < 1) {
            throw new IllegalArgumentException("Catalog cache TTLs must be positive (history at least one second)");
        }
    }
}
