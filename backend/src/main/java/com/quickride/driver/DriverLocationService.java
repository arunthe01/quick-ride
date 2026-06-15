package com.quickride.driver;

import com.quickride.cache.DriverStateCache;
import com.quickride.common.domain.DriverStatus;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.driver.dto.DriverDto;
import com.quickride.matching.DriverMatchingService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

/**
 * Scalable location ingestion: Redis-only hot path (~sub-ms).
 * MySQL writes are batched asynchronously — required for 200k updates/sec.
 */
@Service
@RequiredArgsConstructor
public class DriverLocationService {

    private static final Logger log = LoggerFactory.getLogger(DriverLocationService.class);
    private static final String DIRTY_SET = "driver:dirty-locations";

    private final DriverStateCache driverStateCache;
    private final DriverMatchingService matchingService;
    private final DriverRepository driverRepository;
    private final StringRedisTemplate redis;

    public DriverDto.DriverResponse updateLocation(String driverId, DriverDto.LocationUpdateRequest request) {
        var state = driverStateCache.get(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));

        double lat = request.getLatitude();
        double lng = request.getLongitude();

        driverStateCache.updateLocation(driverId, lat, lng);

        if (state.getStatus() == DriverStatus.OFFLINE) {
            driverStateCache.updateStatus(driverId, DriverStatus.AVAILABLE);
            state.setStatus(DriverStatus.AVAILABLE);
        }

        if (state.getStatus() == DriverStatus.AVAILABLE) {
            matchingService.indexDriverLocation(driverId, state.getRegion(), lat, lng);
        }

        // Mark for async DB flush — no synchronous MySQL write
        redis.opsForSet().add(DIRTY_SET, driverId);

        DriverDto.DriverResponse response = new DriverDto.DriverResponse();
        response.setId(driverId);
        response.setName(state.getName());
        response.setRegion(state.getRegion());
        response.setTier(state.getTier().name());
        response.setStatus(state.getStatus().name());
        response.setLatitude(lat);
        response.setLongitude(lng);
        return response;
    }

    @Async("taskExecutor")
    public void flushDirtyLocations(Set<String> driverIds) {
        for (String driverId : driverIds) {
            try {
                var state = driverStateCache.get(driverId);
                if (state.isEmpty()) continue;

                driverRepository.findById(driverId).ifPresent(driver -> {
                    var s = state.get();
                    if (s.getLatitude() != null) driver.setLatitude(s.getLatitude());
                    if (s.getLongitude() != null) driver.setLongitude(s.getLongitude());
                    driver.setStatus(s.getStatus());
                    driverRepository.save(driver);
                });
            } catch (Exception e) {
                log.warn("Failed to flush location for driver {}", driverId, e);
            }
        }
    }

    public Set<String> popDirtyDrivers(int batchSize) {
        var members = redis.opsForSet().pop(DIRTY_SET, batchSize);
        return members != null ? new HashSet<>(members) : Set.of();
    }
}
