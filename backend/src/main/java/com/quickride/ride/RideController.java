package com.quickride.ride;

import com.quickride.auth.AuthContext;
import com.quickride.auth.UserRole;
import com.quickride.auth.ForbiddenException;
import com.quickride.ride.dto.RideDto;
import com.quickride.trip.TripService;
import com.quickride.trip.dto.TripDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/rides")
@RequiredArgsConstructor
public class RideController {

    private final RideService rideService;
    private final TripService tripService;

    @PostMapping
    public ResponseEntity<RideDto.RideResponse> createRide(
            @Valid @RequestBody RideDto.CreateRideRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        AuthContext.requireRider(request.getRiderId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(rideService.createRide(request, idempotencyKey));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RideDto.RideResponse> getRide(@PathVariable String id) {
        RideDto.RideResponse ride = rideService.getRide(id);
        var user = AuthContext.requireUser();
        if (user.role() == UserRole.RIDER && !user.userId().equals(ride.getRiderId())) {
            throw new ForbiddenException("Cannot access another rider's trip");
        }
        if (user.role() == UserRole.DRIVER
                && (ride.getAssignedDriverId() == null || !user.userId().equals(ride.getAssignedDriverId()))) {
            throw new ForbiddenException("Cannot access unassigned ride");
        }
        return ResponseEntity.ok(ride);
    }

    @GetMapping("/{id}/trip")
    public ResponseEntity<TripDto.TripResponse> getTripForRide(@PathVariable String id) {
        RideDto.RideResponse ride = rideService.getRide(id);
        var user = AuthContext.requireUser();
        if (user.role() == UserRole.RIDER && !user.userId().equals(ride.getRiderId())) {
            throw new ForbiddenException("Cannot access another rider's trip");
        }
        return tripService.getTripByRideId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<RideDto.RideResponse> cancelRide(@PathVariable String id) {
        var user = AuthContext.requireUser();
        if (user.role() != UserRole.RIDER) {
            throw new ForbiddenException("Rider access required");
        }
        return ResponseEntity.ok(rideService.cancelRide(id, user.userId()));
    }
}
