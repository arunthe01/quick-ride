package com.quickride.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickride.ride.dto.RideDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RideCacheService {

    private static final String RIDE_CACHE_PREFIX = "ride:cache:";
    private static final Duration TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public void put(RideDto.RideResponse ride) {
        try {
            redis.opsForValue().set(RIDE_CACHE_PREFIX + ride.getId(),
                    objectMapper.writeValueAsString(ride), TTL);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to cache ride", e);
        }
    }

    public Optional<RideDto.RideResponse> get(String rideId) {
        String json = redis.opsForValue().get(RIDE_CACHE_PREFIX + rideId);
        if (json == null) return Optional.empty();
        try {
            return Optional.of(objectMapper.readValue(json, RideDto.RideResponse.class));
        } catch (JsonProcessingException e) {
            redis.delete(RIDE_CACHE_PREFIX + rideId);
            return Optional.empty();
        }
    }

    public void invalidate(String rideId) {
        redis.delete(RIDE_CACHE_PREFIX + rideId);
    }
}
