package com.quickride.trip;

import com.quickride.auth.AuthContext;
import com.quickride.common.domain.TripStatus;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.driver.Driver;
import com.quickride.driver.DriverRepository;
import com.quickride.payment.Payment;
import com.quickride.payment.PaymentRepository;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import com.quickride.rider.Rider;
import com.quickride.rider.RiderRepository;
import com.quickride.trip.dto.TripDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TripHistoryService {

    private static final int HISTORY_LIMIT = 20;

    private final TripRepository tripRepository;
    private final RideRepository rideRepository;
    private final DriverRepository driverRepository;
    private final RiderRepository riderRepository;
    private final PaymentRepository paymentRepository;

    @Transactional(readOnly = true)
    public List<TripDto.TripHistoryItem> getRiderHistory(String riderId) {
        AuthContext.requireRider(riderId);
        return tripRepository
                .findCompletedTripsForRider(riderId, TripStatus.COMPLETED, PageRequest.of(0, HISTORY_LIMIT))
                .stream()
                .map(this::toHistoryItemForRider)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TripDto.TripHistoryItem> getDriverHistory(String driverId) {
        AuthContext.requireDriver(driverId);
        return tripRepository
                .findByDriverIdAndStatusOrderByEndedAtDesc(driverId, TripStatus.COMPLETED, PageRequest.of(0, HISTORY_LIMIT))
                .stream()
                .map(this::toHistoryItemForDriver)
                .toList();
    }

    private TripDto.TripHistoryItem toHistoryItemForRider(Trip trip) {
        Ride ride = rideRepository.findById(trip.getRideId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + trip.getRideId()));
        Driver driver = driverRepository.findById(trip.getDriverId()).orElse(null);
        return buildHistoryItem(trip, ride, driver != null ? driver.getName() : null, null);
    }

    private TripDto.TripHistoryItem toHistoryItemForDriver(Trip trip) {
        Ride ride = rideRepository.findById(trip.getRideId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + trip.getRideId()));
        Rider rider = riderRepository.findById(ride.getRiderId()).orElse(null);
        return buildHistoryItem(trip, ride, null, rider != null ? rider.getName() : null);
    }

    private TripDto.TripHistoryItem buildHistoryItem(Trip trip, Ride ride, String driverName, String riderName) {
        TripDto.TripHistoryItem item = new TripDto.TripHistoryItem();
        item.setTripId(trip.getId());
        item.setRideId(trip.getRideId());
        item.setStatus(trip.getStatus());
        item.setStartedAt(trip.getStartedAt());
        item.setEndedAt(trip.getEndedAt());
        item.setDistanceKm(trip.getDistanceKm());
        item.setDurationMin(trip.getDurationMin());
        item.setFareAmount(trip.getFareAmount());
        item.setPickupLat(ride.getPickupLat());
        item.setPickupLng(ride.getPickupLng());
        item.setDestLat(ride.getDestLat());
        item.setDestLng(ride.getDestLng());
        item.setDriverId(trip.getDriverId());
        item.setDriverName(driverName);
        item.setRiderId(ride.getRiderId());
        item.setRiderName(riderName);
        paymentRepository.findByTripId(trip.getId())
                .map(Payment::getStatus)
                .map(Enum::name)
                .ifPresent(item::setPaymentStatus);
        return item;
    }
}
