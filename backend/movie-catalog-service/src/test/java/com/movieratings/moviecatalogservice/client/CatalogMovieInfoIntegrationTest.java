package com.movieratings.moviecatalogservice.client;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import com.movieratings.moviecatalogservice.cache.CatalogCache;
import com.movieratings.moviecatalogservice.config.CatalogProperties;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.*;
import com.movieratings.moviecatalogservice.service.MovieCatalogService;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** Real catalog and HTTP adapter, with only Redis and the upstream HTTP server mocked. */
class CatalogMovieInfoIntegrationTest {
    @Test
    void cacheMissesCallMovieInfoAndCacheHitsReuseItsResponses() {
        var properties = new CatalogProperties("http://movie-info:8082", Duration.ofMinutes(10),
                Duration.ofDays(1), 10, Duration.ofDays(30));
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var cache = mock(CatalogCache.class);
        var catalog = new MovieCatalogService(new MovieInfoClient(properties, builder), cache, properties);
        server.expect(requestTo("http://movie-info:8082/movie-info/movies/search?query=alien&page=2"))
                .andRespond(withSuccess("""
                        {"page":2,"totalPages":2,"totalResults":21,"results":[{"movieId":"348","title":"Alien"}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://movie-info:8082/movie-info/movies/348"))
                .andRespond(withSuccess("{\"movieId\":\"348\",\"title\":\"Alien\"}", MediaType.APPLICATION_JSON));
        var request = new MovieSearchRequest(" ALIEN ", 2, "alice");
        var search = catalog.searchMovies(request);
        var movie = catalog.getMovie("348");
        assertThat(search.results().getFirst().movieId()).isEqualTo(movie.movieId());
        verify(cache).put(CatalogCache.searchKey("alien", 2), search, properties.searchTtl());
        verify(cache).put(CatalogCache.movieKey("348"), movie, properties.movieTtl());
        when(cache.get(CatalogCache.searchKey("alien", 2), MovieSearchResponse.class)).thenReturn(search);
        when(cache.get(CatalogCache.movieKey("348"), MovieDetailsResponse.class)).thenReturn(movie);
        assertThat(catalog.searchMovies(request)).isEqualTo(search);
        assertThat(catalog.getMovie("348")).isEqualTo(movie);
        server.verify();
    }
}
