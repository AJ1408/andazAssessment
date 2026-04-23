local key = KEYS[1]
local max_count = tonumber(ARGV[1])

local current_count = redis.call('GET', key)
if current_count == false then
    redis.call('SET', key, 1)
    return 1
end

if tonumber(current_count) < max_count then
    return redis.call('INCR', key)
else
    return -1
end
