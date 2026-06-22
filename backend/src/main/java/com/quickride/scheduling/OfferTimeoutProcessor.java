package com.quickride.scheduling;

import com.quickride.common.domain.RideStatus;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import com.quickride.ride.RideService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Detects rides whose offer window has elapsed and delegates cleanup to RideService.
 */
@Component
@RequiredArgsConstructor
public class OfferTimeoutProcessor {

    private static final Logger log = LoggerFactory.getLogger(OfferTimeoutProcessor.class);
    private static final int BATCH_SIZE = 50;

    private final RideRepository rideRepository;
    private final RideService rideService;

    @Scheduled(fixedRate = 1000)
    public void processExpiredOffers() {
        List<Ride> expired = rideRepository.findExpiredAssignedRides(
                RideStatus.ASSIGNED, Instant.now(), PageRequest.of(0, BATCH_SIZE));
        if (expired.isEmpty()) {
            return;
        }
        if (expired.size() == BATCH_SIZE) {
            log.debug("Processing batch of {} expired offers (more may remain)", BATCH_SIZE);
        }
        for (Ride ride : expired) {
            try {
                rideService.handleExpiredOffer(ride.getId());
            } catch (Exception e) {
                log.error("Failed to process expired offer for ride {}", ride.getId(), e);
            }
        }
    }
}
