package com.quickride.scheduling;

import com.quickride.cache.DistributedLockService;
import com.quickride.cache.DriverStateCache;
import com.quickride.common.domain.DriverStatus;
import com.quickride.common.domain.RideStatus;
import com.quickride.driver.Driver;
import com.quickride.driver.DriverRepository;
import com.quickride.matching.DriverMatchingService;
import com.quickride.notification.NotificationService;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import com.quickride.ride.RideService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Handles offer timeouts and declined offers — re-matches to next available driver.
 */
@Component
@RequiredArgsConstructor
public class OfferTimeoutProcessor {

    private static final Logger log = LoggerFactory.getLogger(OfferTimeoutProcessor.class);
    private static final int MAX_MATCH_ATTEMPTS = 5;

    private final RideRepository rideRepository;
    private final DriverRepository driverRepository;
    private final RideService rideService;
    private final DriverMatchingService matchingService;
    private final DriverStateCache driverStateCache;
    private final DistributedLockService lockService;
    private final NotificationService notificationService;

    @Scheduled(fixedRate = 5000)
    public void processExpiredOffers() {
        List<Ride> expired = rideRepository.findExpiredAssignedRides(RideStatus.ASSIGNED, Instant.now());
        for (Ride ride : expired) {
            try {
                handleExpiredOffer(ride);
            } catch (Exception e) {
                log.error("Failed to process expired offer for ride {}", ride.getId(), e);
            }
        }
    }

    @Transactional
    public void handleExpiredOffer(Ride ride) {
        if (ride.getStatus() != RideStatus.ASSIGNED) return;

        String previousDriver = ride.getAssignedDriverId();
        if (previousDriver != null) {
            lockService.releaseLock(previousDriver, ride.getId());
            driverStateCache.updateStatus(previousDriver, DriverStatus.AVAILABLE);
            driverRepository.findById(previousDriver).ifPresent(d -> {
                d.setStatus(DriverStatus.AVAILABLE);
                driverRepository.save(d);
                if (d.getLatitude() != null && d.getLongitude() != null) {
                    matchingService.indexDriverLocation(d.getId(), d.getRegion(), d.getLatitude(), d.getLongitude());
                }
            });
            notificationService.publishDriverUpdate(previousDriver, "OFFER_EXPIRED",
                    Map.of("rideId", ride.getId()));
        }

        ride.setAssignedDriverId(null);
        ride.setOfferExpiresAt(null);
        ride.setMatchAttempts(ride.getMatchAttempts() + 1);

        if (ride.getMatchAttempts() >= MAX_MATCH_ATTEMPTS) {
            ride.setStatus(RideStatus.CANCELLED);
            rideRepository.save(ride);
            notificationService.publishRideUpdate(ride.getId(), "MATCH_FAILED",
                    Map.of("message", "No driver accepted after " + MAX_MATCH_ATTEMPTS + " attempts"));
            log.warn("Ride {} cancelled after max match attempts", ride.getId());
            return;
        }

        ride.setStatus(RideStatus.MATCHING);
        rideRepository.save(ride);
        notificationService.publishRideUpdate(ride.getId(), "OFFER_TIMEOUT",
                Map.of("attempt", ride.getMatchAttempts()));

        rideService.matchDriver(ride.getId());
    }
}
