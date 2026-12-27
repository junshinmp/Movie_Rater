package com.movieratings.ratingsservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.movieratings.ratingsservice.controller.*;
import com.movieratings.ratingsservice.service.RatingsService;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real service and MVC validation, with no server, application context or external services. */
class RatingsControllerTest {
    @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new RatingsController(new RatingsService(directory.resolve("ratings.json").toString())))
                .setControllerAdvice(new RatingsExceptionHandler()).build();
    }

    @Test
    void storageErrorsReturnServerErrorWithoutExposingFilePaths() throws Exception {
        java.nio.file.Files.writeString(directory.resolve("ratings.json"), "broken");
        mvc.perform(get("/ratings/movies/m")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Ratings storage is unavailable"));
    }

    @Test
    void ratingLifecycle() throws Exception {
        save(4.5);
        mvc.perform(get("/ratings/users/u/movies/m")).andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("u")).andExpect(jsonPath("$.movieId").value("m"))
                .andExpect(jsonPath("$.rating").value(4.5));
        save(2.0);
        mvc.perform(get("/ratings/users/u")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/ratings/movies/m")).andExpect(status().isOk()).andExpect(jsonPath("$[0].rating").value(2.0));
        mvc.perform(get("/ratings/movies/m/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1)).andExpect(jsonPath("$.averageRating").value(2.0));
        mvc.perform(delete("/ratings/users/u/movies/m")).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/ratings/users/u/movies/m")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
        mvc.perform(delete("/ratings/users/u/movies/m")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}", "null", "{", "[]",
        "{\"movieId\":\"m\",\"userId\":\"u\"}",
        "{\"movieId\":\"m\",\"userId\":\"u\",\"rating\":null}",
        "{\"movieId\":\" \",\"userId\":\"u\",\"rating\":2}",
        "{\"movieId\":\"m\",\"userId\":\"\",\"rating\":2}",
        "{\"movieId\":\"m\",\"userId\":\"u\",\"rating\":-1}",
        "{\"movieId\":\"m\",\"userId\":\"u\",\"rating\":6}",
        "{\"movieId\":\"m\",\"userId\":\"u\",\"rating\":\"invalid\"}"
    })
    void invalidJsonOrFieldsReturnBadRequest(String body) throws Exception {
        mvc.perform(post("/ratings").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/ratings/movies/m")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void emptyCollectionsAndUnratedSummary() throws Exception {
        mvc.perform(get("/ratings/users/unknown")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/ratings/movies/unknown")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/ratings/movies/unknown/summary")).andExpect(status().isOk())
                .andExpect(content().json("{\"movieId\":\"unknown\",\"count\":0,\"averageRating\":null}"));
    }

    @Test
    void acceptsBoundaryScores() throws Exception {
        save(0.0);
        save(5.0);
    }

    private void save(double score) throws Exception {
        mvc.perform(post("/ratings").contentType(MediaType.APPLICATION_JSON)
                .content("{\"movieId\":\"m\",\"userId\":\"u\",\"rating\":" + score + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rating").value(score));
    }
}
