package com.movieratings.movieinfoservice.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.movieratings.movieinfoservice.IMovieInfo;
import com.movieratings.movieinfoservice.config.TmdbProperties;
import com.movieratings.movieinfoservice.model.*;

/** TMDB gateway adapted from the supplied TMDBService; returns DTOs rather than raw JSON. */
@Service
public class TMDBService implements IMovieInfo {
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
    public MovieSearchResponseDTO searchMovies(MediaSearchRequestDTO request) {
        validateSearch(request);
        JsonNode root = search("movie", request);
        var results = nodes(root.path("results")).stream().map(m -> {
            validateMedia(m, "movie");
            return new MovieSummaryResponseDTO(text(m, "id"), text(m, "title"), text(m, "overview"),
                    text(m, "release_date"), text(m, "poster_path"), decimal(m, "vote_average"), integer(m, "vote_count"));
        }).toList();
        return new MovieSearchResponseDTO(root.path("page").asInt(), root.path("total_pages").asInt(),
                root.path("total_results").asInt(), results);
    }

    @Override
    public MediaSearchResponseDTO searchMedia(MediaSearchRequestDTO request) {
        validateSearch(request);
        JsonNode root = search("multi", request);
        var results = nodes(root.path("results")).stream()
                .filter(m -> "movie".equals(text(m, "media_type")) || "tv".equals(text(m, "media_type")))
                .map(m -> {
                    String type = text(m, "media_type");
                    validateMedia(m, type);
                    return new MediaSummaryResponseDTO(text(m, "id"), type,
                            text(m, type.equals("tv") ? "name" : "title"), text(m, "overview"),
                            text(m, type.equals("tv") ? "first_air_date" : "release_date"),
                            text(m, "poster_path"), decimal(m, "vote_average"), integer(m, "vote_count"));
                }).toList();
        return new MediaSearchResponseDTO(root.path("page").asInt(), root.path("total_pages").asInt(),
                root.path("total_results").asInt(), results);
    }

    private JsonNode search(String type, MediaSearchRequestDTO request) {
        JsonNode root = fetch("/search/" + type + "?query={query}&include_adult=false&language=en-US&page={page}",
                false, request.query().strip(), request.page());
        if (!root.path("results").isArray() || !root.path("page").isIntegralNumber()
                || !root.path("total_pages").isIntegralNumber() || !root.path("total_results").isIntegralNumber())
            throw new TmdbUnavailableException(null);
        return root;
    }

    @Override
    public MovieDetailsResponseDTO getMovie(String movieId) {
        MediaDetailsResponseDTO m = mediaFromId("movie", movieId);
        return new MovieDetailsResponseDTO(m.mediaId(), m.imdbId(), m.title(), m.originalTitle(), m.overview(),
                m.tagline(), m.releaseDate(), m.runtimeMinutes(), m.genres(), m.originalLanguage(), m.status(),
                m.posterPath(), m.backdropPath(), m.voteAverage(), m.voteCount(), m.cast(), m.directors());
    }

    /** Legacy untyped lookup tries TV only if the movie lookup returns 404. */
    @Override
    public MediaDetailsResponseDTO mediaFromId(String mediaId) {
        validateId(mediaId);
        try { return mediaFromId("movie", mediaId); }
        catch (MediaNotFoundException exception) { return mediaFromId("tv", mediaId); }
    }

    @Override
    public MediaDetailsResponseDTO mediaFromId(String mediaType, String mediaId) {
        validateId(mediaId);
        validateType(mediaType);
        JsonNode m = fetch("/" + mediaType + "/{id}?language=en-US&append_to_response=credits,external_ids", true, mediaId);
        validateMedia(m, mediaType);
        boolean tv = mediaType.equals("tv");
        Integer runtime = integer(m, "runtime");
        if (tv && m.path("episode_run_time").isArray() && !nodes(m.path("episode_run_time")).isEmpty()) {
            JsonNode first = m.path("episode_run_time").get(0);
            runtime = first.isNumber() ? first.asInt() : null;
        }
        String imdbId = text(m, "imdb_id");
        if (imdbId == null) imdbId = text(m.path("external_ids"), "imdb_id");
        return new MediaDetailsResponseDTO(text(m, "id"), mediaType, imdbId,
                text(m, tv ? "name" : "title"), text(m, tv ? "original_name" : "original_title"),
                text(m, "overview"), text(m, "tagline"), text(m, tv ? "first_air_date" : "release_date"),
                runtime, nodes(m.path("genres")).stream().map(g -> text(g, "name")).toList(),
                text(m, "original_language"), text(m, "status"), text(m, "poster_path"), text(m, "backdrop_path"),
                decimal(m, "vote_average"), integer(m, "vote_count"),
                nodes(m.path("credits").path("cast")).stream().limit(10)
                        .map(c -> new CastMemberResponseDTO(text(c, "name"), text(c, "character"), text(c, "profile_path"))).toList(),
                nodes(m.path("credits").path("crew")).stream().filter(c -> "Director".equals(text(c, "job")))
                        .map(c -> text(c, "name")).distinct().toList(),
                integer(m, "number_of_seasons"), integer(m, "number_of_episodes"));
    }

    @Override
    public MediaExistsResponseDTO mediaExists(String mediaId) {
        if (!validId(mediaId)) return new MediaExistsResponseDTO(mediaId, false);
        try {
            validateMedia(fetch("/movie/{id}?language=en-US", true, mediaId), "movie");
            return new MediaExistsResponseDTO(mediaId, true);
        } catch (MediaNotFoundException exception) {
            try {
                validateMedia(fetch("/tv/{id}?language=en-US", true, mediaId), "tv");
                return new MediaExistsResponseDTO(mediaId, true);
            } catch (MediaNotFoundException missing) {
                return new MediaExistsResponseDTO(mediaId, false);
            }
        }
    }

    private JsonNode fetch(String uri, boolean detail, Object... variables) {
        if (apiKey == null || apiKey.isBlank()) throw new TmdbUnavailableException(null);
        var arguments = new ArrayList<Object>(List.of(variables));
        arguments.add(apiKey);
        try {
            String body = client.get().uri(uri + "&api_key={apiKey}", arguments.toArray()).retrieve().body(String.class);
            if (body == null || body.isBlank()) throw new TmdbUnavailableException(null);
            JsonNode root = json.readTree(body);
            if (root == null || !root.isObject()) throw new TmdbUnavailableException(null);
            return root;
        } catch (HttpClientErrorException.NotFound exception) {
            if (detail) throw new MediaNotFoundException();
            throw new TmdbUnavailableException(exception);
        } catch (RestClientException | tools.jackson.core.JacksonException exception) {
            throw new TmdbUnavailableException(exception);
        }
    }

    private static void validateSearch(MediaSearchRequestDTO request) {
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
