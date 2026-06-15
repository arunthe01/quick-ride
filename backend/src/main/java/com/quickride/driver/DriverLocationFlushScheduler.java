package com.quickride.driver;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class DriverLocationFlushScheduler {

    private final DriverLocationService locationService;

    @Scheduled(fixedRate = 10000)
    public void flushLocations() {
        Set<String> dirty = locationService.popDirtyDrivers(500);
        if (!dirty.isEmpty()) {
            locationService.flushDirtyLocations(dirty);
        }
    }
}
