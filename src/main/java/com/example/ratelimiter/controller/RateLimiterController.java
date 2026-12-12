package com.example.ratelimiter.controller;

import com.example.ratelimiter.dto.ConfigureLimitRequest;
import com.example.ratelimiter.dto.RateLimitStatus;
import com.example.ratelimiter.service.RateLimiterService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class RateLimiterController {
    private final RateLimiterService rateLimiterService;

    public RateLimiterController(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    @PostMapping("/data")
    public ResponseEntity<Map<String, Object>> data(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            HttpServletResponse response) {
        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Missing required X-API-Key header"));
        }

        RateLimiterService.RateLimitResult result = rateLimiterService.allowRequest(apiKey);
        response.setHeader("X-RateLimit-Limit", Long.toString(result.limit()));
        response.setHeader("X-RateLimit-Remaining", Long.toString(result.remaining()));
        response.setHeader("X-RateLimit-Reset", Long.toString(result.resetTime() / 1000));

        if (!result.allowed()) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of(
                            "error", "Too Many Requests",
                            "apiKey", apiKey,
                            "limit", result.limit(),
                            "remaining", result.remaining(),
                            "currentRequests", result.currentRequests(),
                            "resetTime", result.resetTime()));
        }
        return ResponseEntity.ok(Map.of(
                "message", "Request processed successfully",
                "apiKey", apiKey,
                "limit", result.limit(),
                "remaining", result.remaining(),
                "currentRequests", result.currentRequests(),
                "resetTime", result.resetTime()));
    }

    @PostMapping("/rate-limit/configure")
    public ResponseEntity<Map<String, Object>> configure(@RequestBody ConfigureLimitRequest request) {
        if (request.getApiKey() == null || request.getApiKey().isBlank()
                || request.getRequestsPerMinute() == null
                || request.getRequestsPerMinute() <= 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "apiKey and a positive requestsPerMinute are required"));
        }
        rateLimiterService.configure(request.getApiKey(), request.getRequestsPerMinute());
        return ResponseEntity.ok(Map.of(
                "apiKey", request.getApiKey(),
                "requestsPerMinute", request.getRequestsPerMinute(),
                "message", "Rate limit configured"));
    }

    @GetMapping("/rate-limit/status/{apiKey}")
    public RateLimitStatus status(@PathVariable String apiKey) {
        return rateLimiterService.getStatus(apiKey);
    }

    @DeleteMapping("/rate-limit/reset/{apiKey}")
    public ResponseEntity<Map<String, Object>> reset(@PathVariable String apiKey) {
        rateLimiterService.reset(apiKey);
        return ResponseEntity.ok(Map.of(
                "apiKey", apiKey,
                "message", "Rate limit reset"));
    }
}
