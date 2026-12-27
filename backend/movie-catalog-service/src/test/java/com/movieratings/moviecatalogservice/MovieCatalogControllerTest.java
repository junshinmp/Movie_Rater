package com.movieratings.moviecatalogservice;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.movieratings.moviecatalogservice.cache.CatalogCache;
import com.movieratings.moviecatalogservice.client.MovieProvider;
import com.movieratings.moviecatalogservice.config.CatalogProperties;
import com.movieratings.moviecatalogservice.controller.*;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.*;
import com.movieratings.moviecatalogservice.service.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MovieCatalogControllerTest {
    private final MovieProvider provider = mock(MovieProvider.class);
    private final CatalogCache cache = mock(CatalogCache.class);
    private MockMvc mvc;
    private MovieCatalogService service;
    static CatalogProperties properties() {
        return new CatalogProperties("https://example.test", Duration.ofMinutes(10),
                Duration.ofDays(1), 3, Duration.ofDays(30));
    }

    @BeforeEach
    void setup() {
        service = new MovieCatalogService(provider, cache, properties());
        mvc = MockMvcBuilders.standaloneSetup(new MovieCatalogController(service))
                .setControllerAdvice(new MovieCatalogExceptionHandler()).build();
    }

    @Test
    void searchDefaultsPageNormalizesAndCachesThenRemembersUser() throws Exception {
        var result = new MovieSearchResponse(1, 1, 1, List.of(
                new MovieSummaryResponse("42", "Example", "Overview", "2020-01-01", null, 8.0, 10)));
        when(provider.search("example movie", 1)).thenReturn(result);
        mvc.perform(get("/catalog/search").param("query", " Example   MOVIE ").param("userId", "u"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.results[0].movieId").value("42"));
        verify(cache).put(CatalogCache.searchKey("example movie", 1), result, properties().searchTtl());
        verify(cache).remember("u", "example movie");
        when(cache.get(CatalogCache.searchKey("example movie", 1), MovieSearchResponse.class)).thenReturn(result);
        mvc.perform(get("/catalog/search").param("query", "example movie").param("userId", "other"))
                .andExpect(status().isOk());
        verify(provider, times(1)).search(anyString(), anyInt());
        verify(cache).remember("other", "example movie");
    }

    @Test
    void validationRejectsBadRequestsBeforeCallingProvider() throws Exception {
        for (String query : List.of("", " ", "x".repeat(201))) {
            mvc.perform(get("/catalog/search").param("query", query).param("userId", "u"))
                    .andExpect(status().isBadRequest());
        }
        for (String page : List.of("0", "501", "abc")) {
            mvc.perform(get("/catalog/search").param("query", "movie").param("userId", "u").param("page", page))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/catalog/search").param("query", "movie")).andExpect(status().isBadRequest());
        for (String id : List.of("0", "-1", "abc", "2147483648")) {
            mvc.perform(get("/catalog/movies/" + id)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(provider, cache);
    }

    @Test
    void movieDetailsAreCachedAndProviderErrorsAreNot() throws Exception {
        var details = new MovieDetailsResponse("42", "tt42", "Example", "Example", "Plot", null,
                "2020-01-01", 120, List.of("Drama"), "en", "Released", null, null,
                8.0, 10, List.of(), List.of("Director"));
        when(provider.movie("42")).thenReturn(details);
        mvc.perform(get("/catalog/movies/42")).andExpect(status().isOk())
                .andExpect(jsonPath("$.runtimeMinutes").value(120));
        verify(cache).put(CatalogCache.movieKey("42"), details, properties().movieTtl());
        when(cache.get(CatalogCache.movieKey("42"), MovieDetailsResponse.class)).thenReturn(details);
        mvc.perform(get("/catalog/movies/42")).andExpect(status().isOk());
        verify(provider, times(1)).movie("42");
        when(provider.movie("43")).thenThrow(new MovieNotFoundException());
        mvc.perform(get("/catalog/movies/43")).andExpect(status().isNotFound());
        when(provider.search("failure", 1)).thenThrow(new MovieProviderException(new RuntimeException("secret")));
        mvc.perform(get("/catalog/search").param("query", "failure").param("userId", "u"))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.detail").value("Movie provider is unavailable"));
        verify(cache, never()).remember(anyString(), anyString());
    }

    @Test
    void recentHistoryAndClearAndUnavailableStorage() throws Exception {
        when(cache.recent("u")).thenReturn(List.of("movie", "other"));
        mvc.perform(get("/catalog/users/u/searches/recent")).andExpect(status().isOk())
                .andExpect(jsonPath("$.searches[0]").value("movie"));
        mvc.perform(delete("/catalog/users/u/searches/recent")).andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(cache).clear("u");
        when(cache.recent("u")).thenThrow(new DataAccessResourceFailureException("secret"));
        mvc.perform(get("/catalog/users/u/searches/recent")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Search history storage is unavailable"));
    }
}
