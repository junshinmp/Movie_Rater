package com.movieratings.moviecatalogservice.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("catalog")
public record CatalogProperties(
        @NotBlank String movieInfoBaseUrl,
        @NotNull Duration searchTtl, @NotNull Duration movieTtl,
        @Min(1) @Max(100) int recentSearchLimit, @NotNull Duration recentSearchTtl) {
    public CatalogProperties {
        if ((searchTtl.isNegative() || searchTtl.isZero())
                || (movieTtl.isNegative() || movieTtl.isZero())
                ||recentSearchTtl.toSeconds() < 1) {
            throw new IllegalArgumentException("Catalog cache TTLs must be positive (history at least one second)");
        }
    }
}
