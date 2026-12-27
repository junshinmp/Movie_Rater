package com.movieratings.ratingsservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.movieratings.ratingsservice.model.RatingsServiceDtos.RatingRequest;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class RatingsApplicationTest {
    @org.junit.jupiter.api.io.TempDir static java.nio.file.Path directory;

    @org.springframework.test.context.DynamicPropertySource
    static void storage(org.springframework.test.context.DynamicPropertyRegistry properties) {
        properties.add("ratings.storage.file", () -> directory.resolve("ratings.json").toString());
    }

    @Autowired private IRatings ratings;

    @Test
    void applicationWiresServiceWithoutOtherComponents() {
        ratings.saveRating(new RatingRequest("context-movie", "context-user", 4.0));
        assertThat(ratings.getRating("context-user", "context-movie").rating()).isEqualTo(4.0);
    }
}
