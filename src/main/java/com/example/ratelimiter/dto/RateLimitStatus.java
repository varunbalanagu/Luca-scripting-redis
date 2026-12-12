package com.example.ratelimiter.dto;

public record RateLimitStatus(
        String apiKey,
        long limit,
        long remaining,
        long reset,
        long resetTime,
        long currentRequests
) {}
