package com.movieratings.moviecatalogservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class MovieCatalogApplicationTest {
    @Autowired private IMovieCatalog catalog;

    @Test
    void wiresWithoutLiveRedisOrTmdbCredentials() {
        assertThat(catalog).isNotNull();
        assertThatThrownBy(() -> catalog.getMovie("invalid")).isInstanceOf(IllegalArgumentException.class);
    }
}
