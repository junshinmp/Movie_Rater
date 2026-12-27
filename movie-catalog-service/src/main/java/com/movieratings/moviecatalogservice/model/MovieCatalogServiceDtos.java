package com.movieratings.moviecatalogservice.model;

import jakarta.validation.constraints.*;
import java.util.List;

/** Request and response DTOs for movie-catalog-service. */
public final class MovieCatalogServiceDtos {
    private MovieCatalogServiceDtos() {}

    public record CastMemberResponse(String name, String character, String profilePath) {}

    /** Provider ratings use TMDB's 0–10 scale, independent of local user ratings. */
    public record MovieDetailsResponse(String movieId, String imdbId, String title,
            String originalTitle, String overview, String tagline, String releaseDate,
            Integer runtimeMinutes, List<String> genres, String originalLanguage,
            String status, String posterPath, String backdropPath, Double voteAverage,
            Integer voteCount, List<CastMemberResponse> cast, List<String> directors) {}

    public record MovieSearchRequest(
            @NotBlank @Size(max = 200) String query,
            @Min(1) @Max(500) Integer page,
            @NotBlank @Size(max = 128) String userId) {
        public MovieSearchRequest { if (page == null) page = 1; }
    }

    public record MovieSearchResponse(int page, int totalPages, int totalResults,
            List<MovieSummaryResponse> results) {}

    public record MovieSummaryResponse(String movieId, String title, String overview,
            String releaseDate, String posterPath, Double voteAverage, Integer voteCount) {}

    /** Search text in newest-first order, suitable for search-bar suggestions. */
    public record RecentSearchesResponse(String userId, List<String> searches) {}
}
