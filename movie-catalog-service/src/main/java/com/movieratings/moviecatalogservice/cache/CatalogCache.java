package com.movieratings.moviecatalogservice.cache;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import com.movieratings.moviecatalogservice.config.CatalogProperties;

import tools.jackson.databind.json.JsonMapper;
 
@Component
public class CatalogCache {
    private static final Logger log = LoggerFactory.getLogger(CatalogCache.class);
    // Atomic across application instances: deduplicate, promote, bound, and expire the list.
    private static final DefaultRedisScript<Long> REMEMBER = new DefaultRedisScript<>("""
            redis.call('LREM', KEYS[1], 0, ARGV[1])
            redis.call('LPUSH', KEYS[1], ARGV[1])
            redis.call('LTRIM', KEYS[1], 0, tonumber(ARGV[2]) - 1)
            redis.call('EXPIRE', KEYS[1], ARGV[3])
            return 1
            """, Long.class);
    private final StringRedisTemplate redis;
    private final CatalogProperties properties;
    private final JsonMapper json = JsonMapper.builder().build();

    public CatalogCache(StringRedisTemplate redis, CatalogProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public <T> T get(String key, Class<T> type) {
        try {
            String value = redis.opsForValue().get(key);
            return value == null ? null : json.readValue(value, type);
        } catch (DataAccessException | tools.jackson.core.JacksonException exception) {
            log.warn("Catalog response cache read failed; fetching from provider");
            return null;
        }
    }

    public void put(String key, Object value, Duration ttl) {
        try {
            redis.opsForValue().set(key, json.writeValueAsString(value), ttl);
        } catch (DataAccessException | tools.jackson.core.JacksonException exception) {
            log.warn("Catalog response cache write failed");
        }
    }

    /** History is best effort during search so a cache outage cannot prevent searching. */
    public void remember(String userId, String query) {
        try {
            redis.execute(REMEMBER, List.of(historyKey(userId)), normalizeQuery(query),
                    Integer.toString(properties.recentSearchLimit()), Long.toString(properties.recentSearchTtl().toSeconds()));
        } catch (DataAccessException exception) {
            log.warn("Recent search could not be saved");
        }
    }

    public List<String> recent(String userId) {
        List<String> values = redis.opsForList().range(historyKey(userId), 0, properties.recentSearchLimit() - 1);
        return values == null ? List.of() : List.copyOf(values);
    }

    public void clear(String userId) { redis.delete(historyKey(userId)); }

    public static String searchKey(String query, int page) {
        return "catalog:v1:search:" + encode(normalizeQuery(query)) + ":" + page;
    }
    public static String movieKey(String movieId) { return "catalog:v1:movie:" + movieId; }
    public static String historyKey(String userId) { return "catalog:v1:recent:" + encode(userId); }
    public static String normalizeQuery(String query) {
        return query.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
