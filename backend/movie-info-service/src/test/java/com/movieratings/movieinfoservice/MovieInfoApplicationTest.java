package com.movieratings.movieinfoservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.movieratings.movieinfoservice.config.TmdbProperties;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "tmdb.api-key=test-key")
class MovieInfoApplicationTest {
    @Autowired private IMovieInfo movieInfo;
    @Autowired private TmdbProperties properties;

    @Test
    void wiresInterfaceAndUsesConfiguredApiKey() {
        assertThat(movieInfo).isNotNull();
        assertThat(properties.apiKey().equals("test-key")).isTrue();
        assertThatThrownBy(() -> movieInfo.getMovie("bad")).isInstanceOf(IllegalArgumentException.class);
    }
}
