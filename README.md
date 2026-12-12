# Redis Distributed Rate Limiter

Spring Boot REST API implementing a distributed Sliding Window Log rate limiter with Redis Lua scripting and Sorted Sets.

## Requirements

- Java 21
- Maven 3.9+
- Docker

## Start Redis

```bash
chmod +x setup-redis.sh
./setup-redis.sh
```

On Windows, run the script from Git Bash or WSL. You can also start Redis manually:

```bash
docker run --name rate-limiter-redis -p 6379:6379 -d redis:7
```

## Build and run

```bash
mvn clean package
mvn spring-boot:run
```

The API listens on `http://localhost:8081`. Port 8080 is commonly occupied by
other local services, so this project uses 8081 by default.

Open `http://localhost:8081/` for the interactive demo. Its live status refreshes
automatically, and its request-flow diagram illustrates how Spring invokes the
atomic Lua script in Redis.

## Configure an API key

```bash
curl -X POST http://localhost:8081/api/rate-limit/configure \
  -H "Content-Type: application/json" \
  -d '{"apiKey":"key123","requestsPerMinute":20}'
```

## Call the protected endpoint

```bash
curl -i -X POST http://localhost:8081/api/data \
  -H "X-API-Key: key123"
```

API keys without a custom configuration use a default limit of 10 requests per minute.

## Check status

```bash
curl http://localhost:8081/api/rate-limit/status/key123
```

## Reset a key

```bash
curl -X DELETE http://localhost:8081/api/rate-limit/reset/key123
```

Every protected response includes `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and `X-RateLimit-Reset`.
