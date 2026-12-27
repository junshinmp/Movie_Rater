package com.movieratings.movieinfoservice.model;

import jakarta.validation.constraints.*;
import java.util.List;

/** Request and response DTOs for movie-info-service. */
public final class MovieInfoServiceDtos {
    private MovieInfoServiceDtos() {}

    public record CastMemberResponse(String name, String character, String profilePath) {}

    public record MediaDetailsResponse(String mediaId, String mediaType, String imdbId,
            String title, String originalTitle, String overview, String tagline, String releaseDate,
            Integer runtimeMinutes, List<String> genres, String originalLanguage, String status,
            String posterPath, String backdropPath, Double voteAverage, Integer voteCount,
            List<CastMemberResponse> cast, List<String> directors,
            Integer numberOfSeasons, Integer numberOfEpisodes) {}

    public record MediaExistsResponse(String mediaId, boolean exists) {}

    public record MediaSearchRequest(@NotBlank @Size(max = 200) String query,
            @Min(1) @Max(500) Integer page) {
        public MediaSearchRequest { if (page == null) page = 1; }
    }

    /** Movies and TV shows from multi-search; pagination counts are TMDB's unfiltered counts. */
    public record MediaSearchResponse(int page, int totalPages, int totalResults,
            List<MediaSummaryResponse> results) {}

    public record MediaSummaryResponse(String mediaId, String mediaType, String title,
            String overview, String releaseDate, String posterPath, Double voteAverage, Integer voteCount) {}

    /** Provider ratings use TMDB's 0–10 scale, independent of local user ratings. */
    public record MovieDetailsResponse(String movieId, String imdbId, String title,
            String originalTitle, String overview, String tagline, String releaseDate,
            Integer runtimeMinutes, List<String> genres, String originalLanguage,
            String status, String posterPath, String backdropPath, Double voteAverage,
            Integer voteCount, List<CastMemberResponse> cast, List<String> directors) {}

    public record MovieSearchResponse(int page, int totalPages, int totalResults,
            List<MovieSummaryResponse> results) {}

    public record MovieSummaryResponse(String movieId, String title, String overview,
            String releaseDate, String posterPath, Double voteAverage, Integer voteCount) {}
}
