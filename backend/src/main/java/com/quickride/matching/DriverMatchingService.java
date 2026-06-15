package com.quickride.matching;

import com.quickride.cache.DriverStateCache;
import com.quickride.common.config.QuickRideProperties;
import com.quickride.common.domain.DriverStatus;
import com.quickride.common.domain.VehicleTier;
import com.quickride.common.util.GeoUtils;
import com.quickride.driver.DriverRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Finds nearby drivers using Redis GEO (fast path) with MySQL fallback.
 */
@Service
@RequiredArgsConstructor
public class DriverMatchingService {

    private static final String GEO_KEY_PREFIX = "drivers:geo:";

    private final DriverRepository driverRepository;
    private final DriverStateCache driverStateCache;
    private final StringRedisTemplate redis;
    private final QuickRideProperties properties;

    public void indexDriverLocation(String driverId, String region, double lat, double lng) {
        redis.opsForGeo().add(geoKey(region), new Point(lng, lat), driverId);
    }

    public void removeDriverFromIndex(String driverId, String region) {
        redis.opsForGeo().remove(geoKey(region), driverId);
    }

    /** Returns candidate driver IDs sorted nearest-first. */
    public List<String> findCandidateDrivers(String region, double pickupLat, double pickupLng, VehicleTier tier) {
        List<String> fromRedis = searchRedis(region, pickupLat, pickupLng, tier);
        if (!fromRedis.isEmpty()) {
            return fromRedis;
        }
        return searchDatabase(region, pickupLat, pickupLng, tier);
    }

    public List<Map<String, Object>> getNearbyDrivers(String region, double lat, double lng) {
        var results = redis.opsForGeo().radius(
                geoKey(region),
                new Circle(new Point(lng, lat), new Distance(properties.getMatchRadiusKm(), Metrics.KILOMETERS))
        );

        if (results == null) {
            return List.of();
        }

        return results.getContent().stream()
                .map(entry -> {
                    String driverId = Objects.requireNonNull(entry.getContent().getName());
                    Map<String, Object> info = new LinkedHashMap<>();
                    info.put("driverId", driverId);
                    info.put("distanceKm", entry.getDistance() != null ? entry.getDistance().getValue() : 0);
                    driverStateCache.get(driverId).ifPresent(state -> {
                        info.put("name", state.getName());
                        info.put("tier", state.getTier().name());
                        info.put("status", state.getStatus().name());
                    });
                    return info;
                })
                .collect(Collectors.toList());
    }

    private List<String> searchRedis(String region, double pickupLat, double pickupLng, VehicleTier tier) {
        var results = redis.opsForGeo().radius(
                geoKey(region),
                new Circle(new Point(pickupLng, pickupLat), new Distance(properties.getMatchRadiusKm(), Metrics.KILOMETERS)),
                RedisGeoCommands.GeoRadiusCommandArgs.newGeoRadiusArgs().sortAscending().limit(10)
        );

        if (results == null || results.getContent().isEmpty()) {
            return List.of();
        }

        List<String> candidates = new ArrayList<>();
        for (var entry : results.getContent()) {
            String driverId = Objects.requireNonNull(entry.getContent().getName());
            if (isAvailableForTier(driverId, tier)) {
                candidates.add(driverId);
            }
        }
        return candidates;
    }

    private List<String> searchDatabase(String region, double pickupLat, double pickupLng, VehicleTier tier) {
        return driverRepository.findAvailableWithLocation(region, DriverStatus.AVAILABLE).stream()
                .filter(driver -> isTierCompatible(driver.getTier(), tier))
                .map(driver -> Map.entry(driver, GeoUtils.haversineKm(
                        pickupLat, pickupLng, driver.getLatitude(), driver.getLongitude())))
                .filter(entry -> entry.getValue() <= properties.getMatchRadiusKm())
                .sorted(Comparator.comparingDouble(Map.Entry::getValue))
                .map(entry -> entry.getKey().getId())
                .collect(Collectors.toList());
    }

    private boolean isAvailableForTier(String driverId, VehicleTier tier) {
        return driverStateCache.get(driverId)
                .filter(state -> state.getStatus() == DriverStatus.AVAILABLE)
                .filter(state -> isTierCompatible(state.getTier(), tier))
                .isPresent();
    }

    private boolean isTierCompatible(VehicleTier driverTier, VehicleTier requestedTier) {
        if (requestedTier == VehicleTier.STANDARD) {
            return true;
        }
        if (requestedTier == VehicleTier.PREMIUM) {
            return driverTier == VehicleTier.PREMIUM || driverTier == VehicleTier.XL;
        }
        return driverTier == VehicleTier.XL;
    }

    private String geoKey(String region) {
        return GEO_KEY_PREFIX + region;
    }
}
