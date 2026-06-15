package com.quickride.matching;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Tracks which drivers have been broadcast an offer for a ride (Uber-style fan-out).
 */
@Service
@RequiredArgsConstructor
public class RideOfferBroadcastService {

    private static final String RIDE_OFFERS_PREFIX = "ride:offers:";
    private static final String DRIVER_OFFERS_PREFIX = "driver:offers:";

    private final StringRedisTemplate redis;

    public void broadcast(String rideId, Set<String> driverIds, Duration ttl) {
        if (driverIds.isEmpty()) {
            return;
        }
        String rideKey = rideOffersKey(rideId);
        redis.opsForSet().add(rideKey, driverIds.toArray(String[]::new));
        redis.expire(rideKey, ttl);

        for (String driverId : driverIds) {
            String driverKey = driverOffersKey(driverId);
            redis.opsForSet().add(driverKey, rideId);
            redis.expire(driverKey, ttl);
        }
    }

    public boolean isOffered(String rideId, String driverId) {
        return Boolean.TRUE.equals(redis.opsForSet().isMember(rideOffersKey(rideId), driverId));
    }

    public Set<String> getOfferedDrivers(String rideId) {
        Set<String> members = redis.opsForSet().members(rideOffersKey(rideId));
        return members != null ? members : Collections.emptySet();
    }

    public Set<String> getPendingRideIds(String driverId) {
        Set<String> members = redis.opsForSet().members(driverOffersKey(driverId));
        return members != null ? new HashSet<>(members) : new HashSet<>();
    }

    public void removeDriver(String rideId, String driverId) {
        redis.opsForSet().remove(rideOffersKey(rideId), driverId);
        redis.opsForSet().remove(driverOffersKey(driverId), rideId);
    }

    public void clear(String rideId) {
        Set<String> drivers = getOfferedDrivers(rideId);
        redis.delete(rideOffersKey(rideId));
        for (String driverId : drivers) {
            redis.opsForSet().remove(driverOffersKey(driverId), rideId);
        }
    }

    private String rideOffersKey(String rideId) {
        return RIDE_OFFERS_PREFIX + rideId;
    }

    private String driverOffersKey(String driverId) {
        return DRIVER_OFFERS_PREFIX + driverId;
    }
}
