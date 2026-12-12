-- KEYS[1]: rate-limit sorted set key
-- KEYS[2]: rate-limit configuration hash
-- ARGV[1]: apiKey
-- ARGV[2]: currentTime in milliseconds
-- ARGV[3]: windowSize in milliseconds
-- ARGV[4]: defaultLimit

local key = KEYS[1]
local config_key = KEYS[2]
local api_key = ARGV[1]
local current_time = tonumber(ARGV[2])
local window = tonumber(ARGV[3])
local default_limit = tonumber(ARGV[4])

local configured_limit = redis.call('HGET', config_key, api_key)
local limit = configured_limit and tonumber(configured_limit) or default_limit
local window_start = current_time - window

redis.call('ZREMRANGEBYSCORE', key, 0, window_start)

local request_count = redis.call('ZCARD', key)
local allowed = 0

if request_count < limit then
  local sequence = redis.call('INCR', key .. ':sequence')
  redis.call('ZADD', key, current_time, tostring(current_time) .. ':' .. tostring(sequence))
  redis.call('EXPIRE', key, math.ceil(window / 1000) + 1)
  redis.call('EXPIRE', key .. ':sequence', math.ceil(window / 1000) + 1)
  request_count = request_count + 1
  allowed = 1
end

local remaining = limit - request_count
if remaining < 0 then remaining = 0 end

local reset_time = current_time + window
local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
if #oldest > 0 then
  reset_time = tonumber(oldest[2]) + window
end

return {allowed, limit, remaining, reset_time, request_count}
