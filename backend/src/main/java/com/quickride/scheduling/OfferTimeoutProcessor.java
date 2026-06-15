package com.quickride.scheduling;

import com.quickride.common.domain.RideStatus;
import com.quickride.matching.RideOfferBroadcastService;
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
import java.util.Set;

/**
 * Handles offer timeouts — re-broadcasts to a new wave of drivers when nobody accepts.
 */
@Component
@RequiredArgsConstructor
public class OfferTimeoutProcessor {

    private static final Logger log = LoggerFactory.getLogger(OfferTimeoutProcessor.class);
    private static final int MAX_MATCH_ATTEMPTS = 5;

    private final RideRepository rideRepository;
    private final RideService rideService;
    private final RideOfferBroadcastService offerBroadcast;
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
        if (ride.getStatus() != RideStatus.ASSIGNED) {
            return;
        }

        if (ride.getAssignedDriverId() != null) {
            return;
        }

        Set<String> offeredDrivers = offerBroadcast.getOfferedDrivers(ride.getId());
        offerBroadcast.clear(ride.getId());

        for (String driverId : offeredDrivers) {
            notificationService.publishDriverUpdate(driverId, "OFFER_EXPIRED",
                    Map.of("rideId", ride.getId()));
        }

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
