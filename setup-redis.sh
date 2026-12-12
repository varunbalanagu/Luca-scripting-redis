#!/bin/bash
# setup-redis.sh: Starts a Redis container for the rate limiter service.

CONTAINER_NAME="rate-limiter-redis"

if ! command -v docker >/dev/null 2>&1; then
  echo "Error: docker is not installed." >&2
  exit 1
fi

if [ "$(docker ps -aq -f name="^/${CONTAINER_NAME}$")" ]; then
  echo "Stopping and removing existing container: ${CONTAINER_NAME}"
  docker stop "${CONTAINER_NAME}" >/dev/null
  docker rm "${CONTAINER_NAME}" >/dev/null
fi

echo "Starting new Redis container: ${CONTAINER_NAME}"
docker run --name "${CONTAINER_NAME}" -p 6379:6379 -d redis:7

echo "Verifying Redis connection..."
sleep 2
if docker exec "${CONTAINER_NAME}" redis-cli PING | grep -q "PONG"; then
  echo "Redis is up and running!"
else
  echo "Failed to connect to Redis."
  exit 1
fi
