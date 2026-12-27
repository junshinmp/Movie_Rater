package com.movieratings.movieinfoservice.service;

import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import com.movieratings.movieinfoservice.IMovieInfo;
import com.movieratings.movieinfoservice.config.TmdbProperties;
import com.movieratings.movieinfoservice.model.MovieInfoServiceDtos.MediaSearchRequest;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class TMDBServiceTest {
    private MockRestServiceServer server;
    private TMDBService service;
    private static final String MOVIE = """
            {"id":42,"title":"Example","runtime":120,"genres":[{"id":1,"name":"Drama"}],
             "external_ids":{"imdb_id":"tt42"},
             "credits":{"cast":[{"name":"Actor","character":"Lead","profile_path":"/actor.jpg"}],
                        "crew":[{"name":"Director","job":"Director"},{"name":"Writer","job":"Writer"}]}}
            """;
    private static final String TV = """
            {"id":42,"name":"A show","original_name":"Original show","first_air_date":"2020-01-01",
             "episode_run_time":[45],"number_of_seasons":3,"number_of_episodes":30,
             "external_ids":{"imdb_id":"tt43"},"genres":[],"credits":{}}
            """;

    @BeforeEach
    @SuppressWarnings("unused") // Invoked reflectively by JUnit before each test.
    void setup() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        service = new TMDBService(new TmdbProperties("https://example.test", "test-key"), builder);
    }

    @AfterEach
    @SuppressWarnings("unused") // Invoked reflectively by JUnit after each test.
    void verify() { server.verify(); }

    @Test
    void movieSearchEncodesQueryAndUsesConfiguredApiKey() {
        server.expect(requestTo("https://example.test/search/movie?query=a%20%26%20b%3F&include_adult=false&language=en-US&page=2&api_key=test-key"))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess("""
                {"page":2,"total_pages":3,"total_results":45,"results":[
                  {"id":42,"title":"Example","overview":"Plot","release_date":"2020-01-01",
                   "poster_path":null,"vote_average":7.5,"vote_count":20,"extra":"ignored"}]}
                """, MediaType.APPLICATION_JSON));
        var response = service.searchMovies(new MediaSearchRequest("a & b?", 2));
        assertThat(response.page()).isEqualTo(2);
        assertThat(response.results().getFirst().movieId()).isEqualTo("42");
        assertThat(response.results().getFirst().posterPath()).isNull();
    }

    @Test
    void multiSearchMapsMoviesAndTvAndFiltersPeople() {
        server.expect(requestTo("https://example.test/search/multi?query=example&include_adult=false&language=en-US&page=1&api_key=test-key"))
                .andRespond(withSuccess("""
                {"page":1,"total_pages":1,"total_results":3,"results":[
                  {"id":42,"media_type":"movie","title":"Movie"},
                  {"id":42,"media_type":"tv","name":"Show","first_air_date":"2020-01-01"},
                  {"id":43,"media_type":"person","name":"Person"}]}
                """, MediaType.APPLICATION_JSON));
        var response = service.searchMedia(new MediaSearchRequest("example", null));
        assertThat(response.results()).hasSize(2);
        assertThat(response.totalResults()).isEqualTo(3);
        assertThat(response.results().get(1).mediaType()).isEqualTo("tv");
        assertThat(response.results().get(1).title()).isEqualTo("Show");
        assertThat(response.results().get(1).releaseDate()).isEqualTo("2020-01-01");
    }

    @Test
    void urlShapedSearchTextIsEncodedAsDataAtTheServicesMovieSearchRoute() {
        server.expect(requestTo("https://example.test/search/movie?query=https%3A%2F%2Fother.test%2Fmovie%3Fapi_key%3Dcaller%26page%3D99&include_adult=false&language=en-US&page=1&api_key=test-key"))
                .andRespond(withSuccess("""
                {"page":1,"total_pages":0,"total_results":0,"results":[]}
                """, MediaType.APPLICATION_JSON));

        IMovieInfo movieInfo = service;
        var response = movieInfo.searchMovies(new MediaSearchRequest("https://other.test/movie?api_key=caller&page=99", null));

        assertThat(response.page()).isEqualTo(1);
        assertThat(response.results()).isEmpty();
    }

    @Test
    void movieDetailsCollectGenresCastDirectorsAndExternalIds() {
        server.expect(requestTo("https://example.test/movie/42?language=en-US&append_to_response=credits,external_ids&api_key=test-key"))
                .andRespond(withSuccess(MOVIE, MediaType.APPLICATION_JSON));
        var movie = service.getMovie("42");
        assertThat(movie.genres()).containsExactly("Drama");
        assertThat(movie.runtimeMinutes()).isEqualTo(120);
        assertThat(movie.cast().getFirst().character()).isEqualTo("Lead");
        assertThat(movie.directors()).containsExactly("Director");
        assertThat(movie.imdbId()).isEqualTo("tt42");
    }

    @Test
    void missingMovieFallsBackToTvAndMapsTvFields() {
        server.expect(requestTo("https://example.test/movie/42?language=en-US&append_to_response=credits,external_ids&api_key=test-key"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo("https://example.test/tv/42?language=en-US&append_to_response=credits,external_ids&api_key=test-key"))
                .andRespond(withSuccess(TV, MediaType.APPLICATION_JSON));
        var show = service.mediaFromId("42");
        assertThat(show.mediaType()).isEqualTo("tv");
        assertThat(show.title()).isEqualTo("A show");
        assertThat(show.runtimeMinutes()).isEqualTo(45);
        assertThat(show.numberOfSeasons()).isEqualTo(3);
        assertThat(show.numberOfEpisodes()).isEqualTo(30);
        assertThat(show.imdbId()).isEqualTo("tt43");
        assertThat(show.cast()).isEmpty();
    }

    @Test
    void explicitTvLookupDoesNotTryMovieAndMovieLookupDoesNotFallBack() {
        server.expect(requestTo("https://example.test/tv/42?language=en-US&append_to_response=credits,external_ids&api_key=test-key"))
                .andRespond(withSuccess(TV, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://example.test/movie/42?language=en-US&append_to_response=credits,external_ids&api_key=test-key"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThat(service.mediaFromId("tv", "42").mediaType()).isEqualTo("tv");
        assertThatThrownBy(() -> service.getMovie("42")).isInstanceOf(MediaNotFoundException.class);
    }

    @Test
    void existsDistinguishesNotFoundAndUpstreamFailures() {
        server.expect(anything()).andRespond(withSuccess(MOVIE, MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(anything()).andRespond(withSuccess(TV, MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThat(service.mediaExists("42").exists()).isTrue();
        assertThat(service.mediaExists("42").exists()).isTrue();
        assertThat(service.mediaExists("42").exists()).isFalse();
        assertThatThrownBy(() -> service.mediaExists("42")).isInstanceOf(TmdbUnavailableException.class);
        assertThat(service.mediaExists(null).exists()).isFalse();
        assertThat(service.mediaExists("bad").exists()).isFalse();
    }

    @Test
    void rateLimitAuthTimeoutAndMalformedResponsesNeverFallBackToTv() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(anything()).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(anything()).andRespond(withException(new java.net.SocketTimeoutException("timeout")));
        String[] invalidBodies = {"broken", "null", "{}", "[]", "{\"results\":[]}"};
        for (String invalid : invalidBodies) server.expect(anything()).andRespond(withSuccess(invalid, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> service.mediaFromId("42")).isInstanceOf(TmdbUnavailableException.class);
        assertThatThrownBy(() -> service.mediaFromId("42")).isInstanceOf(TmdbUnavailableException.class);
        assertThatThrownBy(() -> service.mediaFromId("42")).isInstanceOf(TmdbUnavailableException.class);
        for (String invalid : invalidBodies) {
            assertThatThrownBy(() -> service.searchMovies(new MediaSearchRequest("movie", 1)))
                    .as("Reject malformed response body: %s", invalid)
                    .isInstanceOf(TmdbUnavailableException.class);
        }
    }

    @Test
    void invalidIdsTypesAndMissingCredentialsDoNotCallProvider() {
        for (String id : new String[]{null, " ", "0", "-1", "abc", "2147483648", "https://other.test/movie/42", "/movie/42"}) {
            assertThatThrownBy(() -> service.mediaFromId(id)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> service.getMovie(id)).isInstanceOf(IllegalArgumentException.class);
            assertThat(service.mediaExists(id).exists()).isFalse();
        }
        assertThatThrownBy(() -> service.mediaFromId("person", "42")).isInstanceOf(IllegalArgumentException.class);
        var missing = new TMDBService(new TmdbProperties("https://example.test", ""), RestClient.builder());
        assertThatThrownBy(() -> missing.getMovie("42")).isInstanceOf(TmdbUnavailableException.class);
    }
}
