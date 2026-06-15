package com.quickride.trip;

import com.quickride.common.domain.PaymentStatus;
import com.quickride.common.domain.TripStatus;
import com.quickride.common.exception.InvalidStateTransitionException;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.driver.Driver;
import com.quickride.driver.DriverRepository;
import com.quickride.cache.DriverStateCache;
import com.quickride.common.domain.DriverStatus;
import com.quickride.matching.DriverMatchingService;
import com.quickride.notification.NotificationService;
import com.quickride.payment.PaymentRepository;
import com.quickride.pricing.SurgePricingService;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import com.quickride.ride.RideService;
import com.quickride.trip.dto.TripDto;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TripService {

    private static final Logger log = LoggerFactory.getLogger(TripService.class);

    private final TripRepository tripRepository;
    private final RideRepository rideRepository;
    private final DriverRepository driverRepository;
    private final PaymentRepository paymentRepository;
    private final SurgePricingService surgePricingService;
    private final RideService rideService;
    private final DriverMatchingService matchingService;
    private final DriverStateCache driverStateCache;
    private final NotificationService notificationService;
    private final TripResponseMapper tripMapper;

    @Transactional
    public TripDto.TripResponse startTrip(String tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (trip.getStatus() != TripStatus.PENDING) {
            throw new InvalidStateTransitionException("Only pending trips can be started");
        }

        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setStartedAt(Instant.now());
        trip = tripRepository.save(trip);

        rideService.transitionToInProgress(trip.getRideId());

        TripDto.TripResponse response = tripMapper.toResponse(trip);
        notificationService.publishRideUpdate(trip.getRideId(), "TRIP_STARTED", response);
        notificationService.publishDriverUpdate(trip.getDriverId(), "TRIP_STARTED", Map.of(
                "tripId", tripId, "rideId", trip.getRideId()));
        log.info("Trip {} started", tripId);
        return response;
    }

    @Transactional
    public TripDto.TripResponse endTrip(String tripId, TripDto.EndTripRequest request) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (trip.getStatus() != TripStatus.IN_PROGRESS && trip.getStatus() != TripStatus.PAUSED) {
            throw new InvalidStateTransitionException("Trip cannot be ended from status: " + trip.getStatus());
        }

        Ride ride = rideRepository.findById(trip.getRideId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        double distanceKm = request.getDistanceKm() != null
                ? request.getDistanceKm()
                : com.quickride.common.util.GeoUtils.haversineKm(
                        ride.getPickupLat(), ride.getPickupLng(), ride.getDestLat(), ride.getDestLng());
        double durationMin = request.getDurationMin() != null
                ? request.getDurationMin()
                : com.quickride.common.util.GeoUtils.estimateDurationMinutes(distanceKm);
        BigDecimal fare = surgePricingService.estimateFare(
                ride.getPickupLat(), ride.getPickupLng(),
                ride.getDestLat(), ride.getDestLng(),
                trip.getSurgeMultiplier());

        trip.setStatus(TripStatus.COMPLETED);
        trip.setEndedAt(Instant.now());
        trip.setPausedAt(null);
        trip.setDistanceKm(distanceKm);
        trip.setDurationMin(durationMin);
        trip.setFareAmount(fare);
        trip = tripRepository.save(trip);

        rideService.transitionToCompleted(trip.getRideId());

        Driver driver = driverRepository.findById(trip.getDriverId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));
        driver.setStatus(DriverStatus.AVAILABLE);
        driverRepository.save(driver);
        driverStateCache.updateStatus(driver.getId(), DriverStatus.AVAILABLE);

        if (driver.getLatitude() != null && driver.getLongitude() != null) {
            matchingService.indexDriverLocation(driver.getId(), driver.getRegion(),
                    driver.getLatitude(), driver.getLongitude());
        }

        TripDto.TripResponse response = tripMapper.toResponse(trip);
        notificationService.publishRideUpdate(trip.getRideId(), "TRIP_ENDED", response);
        notificationService.publishDriverUpdate(trip.getDriverId(), "TRIP_ENDED", Map.of(
                "tripId", tripId, "fare", fare));

        log.info("Trip {} ended. Fare: {}", tripId, fare);
        return response;
    }

    @Transactional
    public TripDto.TripResponse pauseTrip(String tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (trip.getStatus() != TripStatus.IN_PROGRESS) {
            throw new InvalidStateTransitionException("Only in-progress trips can be paused");
        }

        trip.setStatus(TripStatus.PAUSED);
        trip.setPausedAt(Instant.now());
        trip = tripRepository.save(trip);

        notificationService.publishRideUpdate(trip.getRideId(), "TRIP_PAUSED", tripMapper.toResponse(trip));
        return tripMapper.toResponse(trip);
    }

    @Transactional
    public TripDto.TripResponse resumeTrip(String tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (trip.getStatus() != TripStatus.PAUSED) {
            throw new InvalidStateTransitionException("Only paused trips can be resumed");
        }

        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setPausedAt(null);
        trip = tripRepository.save(trip);

        TripDto.TripResponse response = tripMapper.toResponse(trip);
        notificationService.publishRideUpdate(trip.getRideId(), "TRIP_RESUMED", response);
        return response;
    }

    @Transactional(readOnly = true)
    public TripDto.TripResponse getTrip(String tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        return tripMapper.toResponse(trip);
    }

    @Transactional(readOnly = true)
    public java.util.Optional<TripDto.TripResponse> getTripByRideId(String rideId) {
        return tripRepository.findByRideId(rideId).map(tripMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public TripDto.TripReceiptResponse getReceipt(String tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (trip.getStatus() != TripStatus.COMPLETED) {
            throw new InvalidStateTransitionException("Receipt is available only for completed trips");
        }

        Ride ride = rideRepository.findById(trip.getRideId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        Driver driver = driverRepository.findById(trip.getDriverId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        TripDto.TripReceiptResponse receipt = new TripDto.TripReceiptResponse();
        receipt.setReceiptId(trip.getId().substring(0, 8).toUpperCase());
        receipt.setTripId(trip.getId());
        receipt.setRideId(trip.getRideId());
        receipt.setDriverId(trip.getDriverId());
        receipt.setDriverName(driver.getName());
        receipt.setStartedAt(trip.getStartedAt());
        receipt.setEndedAt(trip.getEndedAt());
        receipt.setPickupLat(ride.getPickupLat());
        receipt.setPickupLng(ride.getPickupLng());
        receipt.setDestLat(ride.getDestLat());
        receipt.setDestLng(ride.getDestLng());
        receipt.setDistanceKm(trip.getDistanceKm());
        receipt.setDurationMin(trip.getDurationMin());
        receipt.setFareAmount(trip.getFareAmount());
        receipt.setCurrency("USD");
        receipt.setSurgeMultiplier(trip.getSurgeMultiplier());

        paymentRepository.findByTripId(trip.getId()).ifPresentOrElse(payment -> {
            receipt.setPaymentStatus(payment.getStatus().name());
            receipt.setPaymentId(payment.getId());
        }, () -> receipt.setPaymentStatus("UNPAID"));

        return receipt;
    }
}
