package com.movieratings.moviecatalogservice.client;

import java.time.Duration;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import com.movieratings.moviecatalogservice.config.CatalogProperties;
import com.movieratings.moviecatalogservice.service.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class MovieInfoClientTest {
    private MockRestServiceServer server;
    private MovieInfoClient client;

    @BeforeEach
    void setup() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new MovieInfoClient(new CatalogProperties("http://movie-info:8082", Duration.ofMinutes(10),
                Duration.ofDays(1), 10, Duration.ofDays(30)), builder);
    }

    @AfterEach
    void verify() { server.verify(); }

    @Test
    void searchCallsInfoServiceWithEncodedQueryAndNoCredentials() {
        server.expect(requestTo("http://movie-info:8082/movie-info/movies/search?query=a%20%26%20b%3F&page=2"))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess("""
                {"page":2,"totalPages":3,"totalResults":45,"results":[
                  {"movieId":"42","title":"Example","overview":"Plot","posterPath":null}]}
                """, MediaType.APPLICATION_JSON));
        var response = client.search("a & b?", 2);
        assertThat(response.page()).isEqualTo(2);
        assertThat(response.results().getFirst().movieId()).isEqualTo("42");
    }

    @Test
    void detailsAndNotFoundAreReadFromInfoService() {
        server.expect(requestTo("http://movie-info:8082/movie-info/movies/42"))
                .andRespond(withSuccess("""
                {"movieId":"42","title":"Example","runtimeMinutes":120,"genres":["Drama"],
                 "cast":[{"name":"Actor","character":"Lead"}],"directors":["Director"]}
                """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://movie-info:8082/movie-info/movies/43"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        var movie = client.movie("42");
        assertThat(movie.runtimeMinutes()).isEqualTo(120);
        assertThat(movie.cast().getFirst().character()).isEqualTo("Lead");
        assertThatThrownBy(() -> client.movie("43")).isInstanceOf(MovieNotFoundException.class);
    }

    @Test
    void serviceFailuresAreMappedAndMalformedOrEmptyBodiesAreRejected() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        server.expect(anything()).andRespond(withException(new java.net.ConnectException("refused")));
        server.expect(anything()).andRespond(withSuccess("broken", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess("", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> client.movie("42")).isInstanceOf(MovieProviderException.class);
        }
    }
}
