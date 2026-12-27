package com.movieratings.movieinfoservice.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("tmdb")
public record TmdbProperties(@NotBlank String baseUrl, String apiKey) {}
