package io.github.soul999cpu.pulsestream;

import java.time.Duration;
import java.util.Optional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("stack")
class StatsCache {
    private static final Logger log = LoggerFactory.getLogger(StatsCache.class);
    private static final Duration TTL = Duration.ofSeconds(2);
    private static final String PREFIX = "pulsestream:stats:v1:";

    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    StatsCache(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    Optional<SongStats> get(String song) {
        try {
            String value = redis.opsForValue().get(PREFIX + song);
            if (value != null) {
                return Optional.ofNullable(json.readValue(value, SongStats.class));
            }
        } catch (DataAccessException | JsonProcessingException ex) {
            log.debug("Reading from PostgreSQL after a cache miss", ex);
        }
        return Optional.empty();
    }

    void put(String song, SongStats stats) {
        try {
            redis.opsForValue().setIfAbsent(PREFIX + song, json.writeValueAsString(stats), TTL);
        } catch (DataAccessException | JsonProcessingException ex) {
            log.debug("Skipping cache fill", ex);
        }
    }

    void evict(String song) {
        try {
            redis.delete(PREFIX + song);
        } catch (DataAccessException ex) {
            log.debug("Letting cached counts expire", ex);
        }
    }
}
