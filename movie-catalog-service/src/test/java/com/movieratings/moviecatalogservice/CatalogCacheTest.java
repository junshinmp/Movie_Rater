package com.movieratings.moviecatalogservice;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import com.movieratings.moviecatalogservice.cache.CatalogCache;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchResponse;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogCacheTest {
    @Test
    @SuppressWarnings("unchecked")
    void serializesDtosTreatsCorruptValuesAsMissesAndSurvivesRedisOutage() {
        var redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var cache = new CatalogCache(redis, MovieCatalogControllerTest.properties());
        String key = CatalogCache.searchKey("movie", 1);
        var dto = new MovieSearchResponse(1, 0, 0, List.of());
        cache.put(key, dto, Duration.ofMinutes(10));
        verify(values).set(eq(key), contains("\"results\":[]"), eq(Duration.ofMinutes(10)));
        when(values.get(key)).thenReturn("{\"page\":1,\"totalPages\":0,\"totalResults\":0,\"results\":[]}");
        assertThat(cache.get(key, MovieSearchResponse.class)).isEqualTo(dto);
        when(values.get(key)).thenReturn("broken");
        assertThat(cache.get(key, MovieSearchResponse.class)).isNull();
        when(values.get(key)).thenThrow(new DataAccessResourceFailureException("offline"));
        assertThat(cache.get(key, MovieSearchResponse.class)).isNull();
        doThrow(new DataAccessResourceFailureException("offline")).when(values).set(anyString(), anyString(), any(Duration.class));
        assertThatCode(() -> cache.put(key, dto, Duration.ofMinutes(10))).doesNotThrowAnyException();
        when(redis.execute(any(org.springframework.data.redis.core.script.RedisScript.class), anyList(), any(Object[].class)))
                .thenThrow(new DataAccessResourceFailureException("offline"));
        assertThatCode(() -> cache.remember("u", "movie")).doesNotThrowAnyException();
    }
}
