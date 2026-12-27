package com.movieratings.moviecatalogservice;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import com.movieratings.moviecatalogservice.cache.CatalogCache;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchResponse;
import static org.assertj.core.api.Assertions.*;

/** Opt-in test against a disposable Redis instance on REDIS_TEST_PORT. */
@EnabledIfEnvironmentVariable(named = "REDIS_TEST_PORT", matches = "[0-9]+")
class CatalogRedisIntegrationTest {
    @Test
    void atomicHistoryIsBoundedIsolatedDeduplicatedAndExpires() throws Exception {
        var connection = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("REDIS_TEST_PORT")));
        connection.afterPropertiesSet();
        connection.start();
        var redis = new StringRedisTemplate(connection);
        var cache = new CatalogCache(redis, MovieCatalogControllerTest.properties());
        String user = "test-" + java.util.UUID.randomUUID();
        try {
            cache.remember(user, " ONE ");
            cache.remember(user, "two");
            cache.remember(user, "three");
            cache.remember(user, "four");
            cache.remember(user, "TWO");
            assertThat(cache.recent(user)).containsExactly("two", "four", "three");
            assertThat(cache.recent(user + "other")).isEmpty();
            assertThat(redis.getExpire(CatalogCache.historyKey(user))).isBetween(1L, Duration.ofDays(30).toSeconds());
            cache.clear(user);
            assertThat(cache.recent(user)).isEmpty();
            String key = "catalog:test:" + user;
            var result = new MovieSearchResponse(1, 0, 0, List.of());
            cache.put(key, result, Duration.ofMillis(100));
            assertThat(cache.get(key, MovieSearchResponse.class)).isEqualTo(result);
            Thread.sleep(150);
            assertThat(cache.get(key, MovieSearchResponse.class)).isNull();
            cache.remember(user, "temporary");
            redis.expire(CatalogCache.historyKey(user), Duration.ofMillis(100));
            Thread.sleep(150);
            assertThat(cache.recent(user)).isEmpty();
        } finally {
            cache.clear(user);
            connection.destroy();
        }
    }
}
