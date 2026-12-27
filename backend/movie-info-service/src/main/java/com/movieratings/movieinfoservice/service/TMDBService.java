package com.movieratings.movieinfoservice.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.client.*;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.movieratings.movieinfoservice.IMovieInfo;
import com.movieratings.movieinfoservice.config.TmdbProperties;
import com.movieratings.movieinfoservice.model.MovieInfoServiceDtos.*;

/** TMDB gateway adapted from the supplied TMDBService; returns DTOs rather than raw JSON. */
@Service
@Primary
public class TMDBService implements IMovieInfo {
    /** Provider routes are selected by the operation, never supplied by a caller. */
    private enum Operation {
        SEARCH_MOVIES("/search/movie?query={query}&include_adult=false&language=en-US&page={page}", false),
        SEARCH_MEDIA("/search/multi?query={query}&include_adult=false&language=en-US&page={page}", false),
        MOVIE_DETAILS("/movie/{id}?language=en-US&append_to_response=credits,external_ids", true),
        TV_DETAILS("/tv/{id}?language=en-US&append_to_response=credits,external_ids", true),
        MOVIE_EXISTS("/movie/{id}?language=en-US", true),
        TV_EXISTS("/tv/{id}?language=en-US", true);

        private final String uriTemplate;
        private final boolean detail;

        Operation(String uriTemplate, boolean detail) {
            this.uriTemplate = uriTemplate;
            this.detail = detail;
        }
    }

    private final RestClient client;
    private final String apiKey;
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    public TMDBService(TmdbProperties properties) { this(properties, httpBuilder()); }

    private static RestClient.Builder httpBuilder() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(factory);
    }

    TMDBService(TmdbProperties properties, RestClient.Builder builder) {
        apiKey = properties.apiKey();
        client = builder.baseUrl(properties.baseUrl()).build();
    }

    @Override
    public MovieSearchResponse searchMovies(MediaSearchRequest request) {
        validateSearch(request);
        JsonNode root = search(Operation.SEARCH_MOVIES, request);
        var results = nodes(root.path("results")).stream().map(m -> {
            validateMedia(m, "movie");
            return new MovieSummaryResponse(text(m, "id"), text(m, "title"), text(m, "overview"),
                    text(m, "release_date"), text(m, "poster_path"), decimal(m, "vote_average"), integer(m, "vote_count"));
        }).toList();
        return new MovieSearchResponse(root.path("page").asInt(), root.path("total_pages").asInt(),
                root.path("total_results").asInt(), results);
    }

    @Override
    public MediaSearchResponse searchMedia(MediaSearchRequest request) {
        validateSearch(request);
        JsonNode root = search(Operation.SEARCH_MEDIA, request);
        var results = nodes(root.path("results")).stream()
                .filter(m -> "movie".equals(text(m, "media_type")) || "tv".equals(text(m, "media_type")))
                .map(m -> {
                    String type = text(m, "media_type");
                    validateMedia(m, type);
                    return new MediaSummaryResponse(text(m, "id"), type,
                            text(m, type.equals("tv") ? "name" : "title"), text(m, "overview"),
                            text(m, type.equals("tv") ? "first_air_date" : "release_date"),
                            text(m, "poster_path"), decimal(m, "vote_average"), integer(m, "vote_count"));
                }).toList();
        return new MediaSearchResponse(root.path("page").asInt(), root.path("total_pages").asInt(),
                root.path("total_results").asInt(), results);
    }

    private JsonNode search(Operation operation, MediaSearchRequest request) {
        JsonNode root = fetch(operation, request.query().strip(), request.page());
        if (!root.path("results").isArray() || !root.path("page").isIntegralNumber()
                || !root.path("total_pages").isIntegralNumber() || !root.path("total_results").isIntegralNumber())
            throw new TmdbUnavailableException(null);
        return root;
    }

    @Override
    public MovieDetailsResponse getMovie(String movieId) {
        MediaDetailsResponse m = mediaFromId("movie", movieId);
        return new MovieDetailsResponse(m.mediaId(), m.imdbId(), m.title(), m.originalTitle(), m.overview(),
                m.tagline(), m.releaseDate(), m.runtimeMinutes(), m.genres(), m.originalLanguage(), m.status(),
                m.posterPath(), m.backdropPath(), m.voteAverage(), m.voteCount(), m.cast(), m.directors());
    }

    /** Legacy untyped lookup tries TV only if the movie lookup returns 404. */
    @Override
    public MediaDetailsResponse mediaFromId(String mediaId) {
        validateId(mediaId);
        try { return mediaFromId("movie", mediaId); }
        catch (MediaNotFoundException exception) { return mediaFromId("tv", mediaId); }
    }

    @Override
    public MediaDetailsResponse mediaFromId(String mediaType, String mediaId) {
        validateId(mediaId);
        validateType(mediaType);
        JsonNode m = fetch(mediaType.equals("tv") ? Operation.TV_DETAILS : Operation.MOVIE_DETAILS, mediaId);
        validateMedia(m, mediaType);
        boolean tv = mediaType.equals("tv");
        Integer runtime = integer(m, "runtime");
        if (tv && m.path("episode_run_time").isArray() && !nodes(m.path("episode_run_time")).isEmpty()) {
            JsonNode first = m.path("episode_run_time").get(0);
            runtime = first.isNumber() ? first.asInt() : null;
        }
        String imdbId = text(m, "imdb_id");
        if (imdbId == null) imdbId = text(m.path("external_ids"), "imdb_id");
        return new MediaDetailsResponse(text(m, "id"), mediaType, imdbId,
                text(m, tv ? "name" : "title"), text(m, tv ? "original_name" : "original_title"),
                text(m, "overview"), text(m, "tagline"), text(m, tv ? "first_air_date" : "release_date"),
                runtime, nodes(m.path("genres")).stream().map(g -> text(g, "name")).toList(),
                text(m, "original_language"), text(m, "status"), text(m, "poster_path"), text(m, "backdrop_path"),
                decimal(m, "vote_average"), integer(m, "vote_count"),
                nodes(m.path("credits").path("cast")).stream().limit(10)
                        .map(c -> new CastMemberResponse(text(c, "name"), text(c, "character"), text(c, "profile_path"))).toList(),
                nodes(m.path("credits").path("crew")).stream().filter(c -> "Director".equals(text(c, "job")))
                        .map(c -> text(c, "name")).distinct().toList(),
                integer(m, "number_of_seasons"), integer(m, "number_of_episodes"));
    }

    @Override
    public MediaExistsResponse mediaExists(String mediaId) {
        if (!validId(mediaId)) return new MediaExistsResponse(mediaId, false);
        try {
            validateMedia(fetch(Operation.MOVIE_EXISTS, mediaId), "movie");
            return new MediaExistsResponse(mediaId, true);
        } catch (MediaNotFoundException exception) {
            try {
                validateMedia(fetch(Operation.TV_EXISTS, mediaId), "tv");
                return new MediaExistsResponse(mediaId, true);
            } catch (MediaNotFoundException missing) {
                return new MediaExistsResponse(mediaId, false);
            }
        }
    }

    private JsonNode fetch(Operation operation, Object... variables) {
        if (apiKey == null || apiKey.isBlank()) throw new TmdbUnavailableException(null);
        var arguments = new ArrayList<Object>(List.of(variables));
        arguments.add(apiKey);
        try {
            String body = client.get().uri(operation.uriTemplate + "&api_key={apiKey}", arguments.toArray())
                    .retrieve().body(String.class);
            if (body == null || body.isBlank()) throw new TmdbUnavailableException(null);
            JsonNode root = json.readTree(body);
            if (root == null || !root.isObject()) throw new TmdbUnavailableException(null);
            return root;
        } catch (HttpClientErrorException.NotFound exception) {
            if (operation.detail) throw new MediaNotFoundException();
            throw new TmdbUnavailableException(exception);
        } catch (RestClientException | tools.jackson.core.JacksonException exception) {
            throw new TmdbUnavailableException(exception);
        }
    }

    private static void validateSearch(MediaSearchRequest request) {
        if (request == null || request.query() == null || request.query().isBlank() || request.query().length() > 200)
            throw new IllegalArgumentException("query must be nonblank and at most 200 characters");
        if (request.page() < 1 || request.page() > 500) throw new IllegalArgumentException("page must be between 1 and 500");
    }
    private static void validateId(String id) {
        if (!validId(id)) throw new IllegalArgumentException("mediaId must be a positive TMDB integer ID");
    }
    private static boolean validId(String id) {
        if (id == null || !id.matches("[1-9][0-9]{0,9}")) return false;
        try { Integer.valueOf(id); return true; }
        catch (NumberFormatException exception) { return false; }
    }
    private static void validateType(String type) {
        if (!"movie".equals(type) && !"tv".equals(type)) throw new IllegalArgumentException("mediaType must be movie or tv");
    }
    private static void validateMedia(JsonNode media, String type) {
        if (!media.path("id").isIntegralNumber() || media.path("id").asLong() <= 0
                || !media.path(type.equals("tv") ? "name" : "title").isString())
            throw new TmdbUnavailableException(null);
    }
    private static List<JsonNode> nodes(JsonNode node) {
        return node.isArray() ? StreamSupport.stream(node.spliterator(), false).toList() : List.of();
    }
    private static String text(JsonNode node, String field) {
        return node.path(field).isMissingNode() || node.path(field).isNull() ? null : node.path(field).asString();
    }
    private static Integer integer(JsonNode node, String field) {
        return node.path(field).isNumber() ? node.path(field).asInt() : null;
    }
    private static Double decimal(JsonNode node, String field) {
        return node.path(field).isNumber() ? node.path(field).asDouble() : null;
    }
}
