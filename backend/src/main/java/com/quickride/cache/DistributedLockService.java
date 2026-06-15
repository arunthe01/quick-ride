package com.quickride.cache;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * Redis-based distributed locks for atomic driver allocation under concurrent ride requests.
 */
@Service
@RequiredArgsConstructor
public class DistributedLockService {

    private static final String LOCK_PREFIX = "driver:lock:";

    private final StringRedisTemplate redis;

    public boolean tryLockDriver(String driverId, String rideId, Duration ttl) {
        Boolean acquired = redis.opsForValue().setIfAbsent(
                LOCK_PREFIX + driverId, rideId, ttl);
        return Boolean.TRUE.equals(acquired);
    }

    public void releaseLock(String driverId, String rideId) {
        String key = LOCK_PREFIX + driverId;
        String holder = redis.opsForValue().get(key);
        if (rideId.equals(holder)) {
            redis.delete(key);
        }
    }

    public boolean isLocked(String driverId) {
        return Boolean.TRUE.equals(redis.hasKey(LOCK_PREFIX + driverId));
    }

    public String lockToken() {
        return UUID.randomUUID().toString();
    }
}
