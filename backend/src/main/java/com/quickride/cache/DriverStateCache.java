package com.quickride.cache;

import com.quickride.common.domain.DriverStatus;
import com.quickride.common.domain.VehicleTier;
import com.quickride.driver.Driver;
import com.quickride.driver.DriverRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Hot-path driver state in Redis — avoids MySQL on every location update (200k/sec target).
 * Hash key: driver:state:{driverId}
 */
@Service
@RequiredArgsConstructor
public class DriverStateCache {

    private static final String STATE_PREFIX = "driver:state:";
    private static final Duration STATE_TTL = Duration.ofHours(24);

    private final StringRedisTemplate redis;
    private final DriverRepository driverRepository;

    public void warmFromDb(Driver driver) {
        Map<String, String> fields = new HashMap<>();
        fields.put("status", driver.getStatus().name());
        fields.put("tier", driver.getTier().name());
        fields.put("region", driver.getRegion());
        fields.put("name", driver.getName());
        if (driver.getLatitude() != null) fields.put("lat", String.valueOf(driver.getLatitude()));
        if (driver.getLongitude() != null) fields.put("lng", String.valueOf(driver.getLongitude()));
        redis.opsForHash().putAll(STATE_PREFIX + driver.getId(), fields);
        redis.expire(STATE_PREFIX + driver.getId(), STATE_TTL);
    }

    public void updateLocation(String driverId, double lat, double lng) {
        String key = STATE_PREFIX + driverId;
        redis.opsForHash().put(key, "lat", String.valueOf(lat));
        redis.opsForHash().put(key, "lng", String.valueOf(lng));
        redis.opsForHash().put(key, "updatedAt", String.valueOf(System.currentTimeMillis()));
        redis.expire(key, STATE_TTL);
    }

    public void updateStatus(String driverId, DriverStatus status) {
        redis.opsForHash().put(STATE_PREFIX + driverId, "status", status.name());
    }

    public Optional<CachedDriverState> get(String driverId) {
        Map<Object, Object> raw = redis.opsForHash().entries(STATE_PREFIX + driverId);
        if (raw.isEmpty()) {
            return driverRepository.findById(driverId).map(d -> {
                warmFromDb(d);
                return toState(d.getId(), redis.opsForHash().entries(STATE_PREFIX + driverId));
            });
        }
        return Optional.of(toState(driverId, raw));
    }

    public boolean exists(String driverId) {
        return Boolean.TRUE.equals(redis.hasKey(STATE_PREFIX + driverId))
                || driverRepository.existsById(driverId);
    }

    private CachedDriverState toState(String driverId, Map<Object, Object> raw) {
        CachedDriverState state = new CachedDriverState();
        state.setDriverId(driverId);
        state.setStatus(DriverStatus.valueOf((String) raw.get("status")));
        state.setTier(VehicleTier.valueOf((String) raw.get("tier")));
        state.setRegion((String) raw.get("region"));
        state.setName((String) raw.get("name"));
        if (raw.get("lat") != null) state.setLatitude(Double.parseDouble((String) raw.get("lat")));
        if (raw.get("lng") != null) state.setLongitude(Double.parseDouble((String) raw.get("lng")));
        return state;
    }

    @lombok.Data
    public static class CachedDriverState {
        private String driverId;
        private DriverStatus status;
        private VehicleTier tier;
        private String region;
        private String name;
        private Double latitude;
        private Double longitude;
    }
}
