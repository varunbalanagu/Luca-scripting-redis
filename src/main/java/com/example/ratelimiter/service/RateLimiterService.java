package com.example.ratelimiter.service;

import com.example.ratelimiter.dto.RateLimitStatus;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class RateLimiterService {
    public static final int DEFAULT_LIMIT = 10;
    public static final long WINDOW_MILLIS = 60_000L;
    public static final String CONFIG_HASH = "rate-limit-configs";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisScript<List<Long>> rateLimiterScript;

    public RateLimiterService(RedisTemplate<String, Object> redisTemplate,
                              RedisScript<List<Long>> rateLimiterScript) {
        this.redisTemplate = redisTemplate;
        this.rateLimiterScript = rateLimiterScript;
    }

    public RateLimitResult allowRequest(String apiKey) {
        long now = Instant.now().toEpochMilli();
        String logKey = logKey(apiKey);
        List<Long> result = redisTemplate.execute(
                rateLimiterScript,
                List.of(logKey, CONFIG_HASH),
                apiKey, Long.toString(now), Long.toString(WINDOW_MILLIS),
                Integer.toString(DEFAULT_LIMIT));
        if (result == null || result.size() < 4) {
            throw new IllegalStateException("Redis Lua script returned an invalid result");
        }
        return new RateLimitResult(result.get(0) == 1L, result.get(1),
                result.get(2), result.get(3), result.get(4));
    }

    public void configure(String apiKey, int requestsPerMinute) {
        redisTemplate.opsForHash().put(CONFIG_HASH, apiKey, Integer.toString(requestsPerMinute));
    }

    public RateLimitStatus getStatus(String apiKey) {
        long now = Instant.now().toEpochMilli();
        String logKey = logKey(apiKey);
        Object configured = redisTemplate.opsForHash().get(CONFIG_HASH, apiKey);
        long limit = configured == null ? DEFAULT_LIMIT : Long.parseLong(configured.toString());

        redisTemplate.opsForZSet().removeRangeByScore(logKey, 0, now - WINDOW_MILLIS);
        Long count = redisTemplate.opsForZSet().zCard(logKey);
        long currentRequests = count == null ? 0L : count;
        long remaining = Math.max(0L, limit - currentRequests);

        Long oldestReset = null;
        org.springframework.data.redis.core.ZSetOperations.TypedTuple<Object> oldest =
                redisTemplate.opsForZSet().rangeWithScores(logKey, 0, 0).stream()
                        .findFirst().orElse(null);
        if (oldest != null && oldest.getScore() != null) {
            oldestReset = (long) Math.ceil(oldest.getScore()) + WINDOW_MILLIS;
        }
        if (oldestReset == null || oldestReset < now) {
            oldestReset = now + WINDOW_MILLIS;
        }

        return new RateLimitStatus(apiKey, limit, remaining, oldestReset / 1000,
                oldestReset, currentRequests);
    }

    public void reset(String apiKey) {
        redisTemplate.delete(logKey(apiKey));
    }

    public String logKey(String apiKey) {
        return "rate-limit-log:" + apiKey;
    }

    public record RateLimitResult(
            boolean allowed,
            long limit,
            long remaining,
            long resetTime,
            long currentRequests
    ) {}
}
