package com.quickride.cache;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Ride-level distributed lock so only one driver can accept a given ride under concurrency.
 */
@Service
@RequiredArgsConstructor
public class DistributedLockService {

    private static final String RIDE_ACCEPT_PREFIX = "ride:accept:";

    private final StringRedisTemplate redis;

    /**
     * First driver to acquire wins acceptance for this ride (SETNX + TTL).
     * Used together with {@code findByIdForUpdate} on the ride row.
     */
    public boolean tryLockRideForAccept(String rideId, String driverId, Duration ttl) {
        Boolean acquired = redis.opsForValue().setIfAbsent(
                RIDE_ACCEPT_PREFIX + rideId, driverId, ttl);
        return Boolean.TRUE.equals(acquired);
    }

    public void releaseRideAcceptLock(String rideId, String driverId) {
        String key = RIDE_ACCEPT_PREFIX + rideId;
        String holder = redis.opsForValue().get(key);
        if (driverId.equals(holder)) {
            redis.delete(key);
        }
    }
}
