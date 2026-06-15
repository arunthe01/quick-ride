package com.quickride.driver;

import com.quickride.auth.AuthContext;
import com.quickride.driver.dto.DriverDto;
import com.quickride.trip.Trip;
import com.quickride.trip.TripHistoryService;
import com.quickride.trip.TripResponseMapper;
import com.quickride.trip.dto.TripDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/drivers")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;
    private final TripResponseMapper tripMapper;
    private final TripHistoryService tripHistoryService;

    @PostMapping("/{id}/location")
    public ResponseEntity<DriverDto.DriverResponse> updateLocation(
            @PathVariable String id,
            @Valid @RequestBody DriverDto.LocationUpdateRequest request) {
        AuthContext.requireDriver(id);
        return ResponseEntity.ok(driverService.updateLocation(id, request));
    }

    @PostMapping("/{id}/offline")
    public ResponseEntity<DriverDto.DriverResponse> goOffline(@PathVariable String id) {
        AuthContext.requireDriver(id);
        return ResponseEntity.ok(driverService.goOffline(id));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<TripDto.TripResponse> acceptRide(
            @PathVariable String id,
            @Valid @RequestBody DriverDto.AcceptRideRequest request) {
        AuthContext.requireDriver(id);
        Trip trip = driverService.acceptRide(id, request.getRideId());
        return ResponseEntity.ok(tripMapper.toResponse(trip));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<Void> declineRide(
            @PathVariable String id,
            @Valid @RequestBody DriverDto.AcceptRideRequest request) {
        AuthContext.requireDriver(id);
        driverService.declineRide(id, request.getRideId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<DriverDto.DriverResponse> getDriver(@PathVariable String id) {
        AuthContext.requireDriver(id);
        return ResponseEntity.ok(driverService.getDriver(id));
    }

    @GetMapping("/{id}/pending-offers")
    public List<DriverDto.PendingOfferResponse> getPendingOffers(@PathVariable String id) {
        AuthContext.requireDriver(id);
        return driverService.getPendingOffers(id);
    }

    @GetMapping("/{id}/pending-offer")
    public ResponseEntity<DriverDto.PendingOfferResponse> getPendingOffer(@PathVariable String id) {
        AuthContext.requireDriver(id);
        return driverService.getPendingOffer(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}/active-trip")
    public ResponseEntity<TripDto.TripResponse> getActiveTrip(@PathVariable String id) {
        AuthContext.requireDriver(id);
        return driverService.getActiveTrip(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}/trip-history")
    public List<TripDto.TripHistoryItem> getTripHistory(@PathVariable String id) {
        AuthContext.requireDriver(id);
        return tripHistoryService.getDriverHistory(id);
    }
}
