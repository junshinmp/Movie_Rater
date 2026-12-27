package com.movieratings.movieinfoservice.service;

import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import com.movieratings.movieinfoservice.config.TmdbProperties;
import com.movieratings.movieinfoservice.controller.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MovieInfoControllerTest {
    private MockRestServiceServer provider;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        var builder = RestClient.builder();
        provider = MockRestServiceServer.bindTo(builder).build();
        var service = new TMDBService(new TmdbProperties("https://example.test", "test-key"), builder);
        mvc = MockMvcBuilders.standaloneSetup(new MovieInfoController(service))
                .setControllerAdvice(new MovieInfoExceptionHandler()).build();
    }

    @AfterEach
    void verify() { provider.verify(); }

    @Test
    void searchDefaultsPageAndReturnsDtoRatherThanRawProviderJson() throws Exception {
        provider.expect(requestTo("https://example.test/search/movie?query=example&include_adult=false&language=en-US&page=1&api_key=test-key"))
                .andRespond(withSuccess("""
                {"page":1,"total_pages":1,"total_results":1,"results":[{"id":42,"title":"Example"}]}
                """, MediaType.APPLICATION_JSON));
        mvc.perform(get("/movie-info/movies/search").param("query", "example"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.results[0].movieId").value("42"))
                .andExpect(jsonPath("$.totalPages").value(1)).andExpect(jsonPath("$.results[0].id").doesNotExist());
    }

    @Test
    void mediaSearchTypedUntypedAndExistsRoutesAreUnambiguous() throws Exception {
        provider.expect(anything()).andRespond(withSuccess("""
                {"page":1,"total_pages":0,"total_results":0,"results":[]}
                """, MediaType.APPLICATION_JSON));
        provider.expect(requestTo("https://example.test/tv/42?language=en-US&append_to_response=credits,external_ids&api_key=test-key"))
                .andRespond(withSuccess("{\"id\":42,\"name\":\"Show\"}", MediaType.APPLICATION_JSON));
        provider.expect(requestTo("https://example.test/movie/42?language=en-US&append_to_response=credits,external_ids&api_key=test-key"))
                .andRespond(withSuccess("{\"id\":42,\"title\":\"Movie\"}", MediaType.APPLICATION_JSON));
        provider.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
        provider.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
        mvc.perform(get("/movie-info/media/search").param("query", "example"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.results").isEmpty());
        mvc.perform(get("/movie-info/media/tv/42")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaType").value("tv")).andExpect(jsonPath("$.title").value("Show"));
        mvc.perform(get("/movie-info/media/42")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaType").value("movie"));
        mvc.perform(get("/movie-info/media/43/exists")).andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false));
    }

    @Test
    void validationRejectsInvalidQueriesPagesIdsAndTypes() throws Exception {
        for (String query : new String[]{"", " ", "x".repeat(201)}) {
            mvc.perform(get("/movie-info/movies/search").param("query", query)).andExpect(status().isBadRequest());
        }
        for (String page : new String[]{"0", "501", "abc"}) {
            mvc.perform(get("/movie-info/media/search").param("query", "example").param("page", page))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/movie-info/movies/search")).andExpect(status().isBadRequest());
        mvc.perform(get("/movie-info/movies/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/movie-info/media/person/42")).andExpect(status().isBadRequest());
        mvc.perform(get("/movie-info/media/bad/exists")).andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false));
    }

    @Test
    void missingAndFailedProviderResponsesHaveSanitizedErrors() throws Exception {
        provider.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
        provider.expect(anything()).andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("test-key is invalid"));
        mvc.perform(get("/movie-info/movies/42")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Media not found"));
        mvc.perform(get("/movie-info/media/42/exists")).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("Movie metadata provider is unavailable"));
    }
}
