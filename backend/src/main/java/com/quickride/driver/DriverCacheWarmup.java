package com.quickride.driver;

import com.quickride.cache.DriverStateCache;
import com.quickride.common.domain.DriverStatus;
import com.quickride.matching.DriverMatchingService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/** Loads seed drivers into Redis GEO index on startup. */
@Component
@RequiredArgsConstructor
public class DriverCacheWarmup {

    private static final Logger log = LoggerFactory.getLogger(DriverCacheWarmup.class);

    private final DriverRepository driverRepository;
    private final DriverStateCache driverStateCache;
    private final DriverMatchingService matchingService;

    @EventListener(ApplicationReadyEvent.class)
    public void warmCache() {
        List<Driver> drivers = driverRepository.findAll();
        int indexed = 0;

        for (Driver driver : drivers) {
            driverStateCache.warmFromDb(driver);
            if (driver.getStatus() == DriverStatus.AVAILABLE
                    && driver.getLatitude() != null
                    && driver.getLongitude() != null) {
                matchingService.indexDriverLocation(
                        driver.getId(), driver.getRegion(),
                        driver.getLatitude(), driver.getLongitude());
                indexed++;
            }
        }

        log.info("Warmed Redis cache: {} drivers total, {} indexed for matching", drivers.size(), indexed);
    }
}
