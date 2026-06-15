package com.quickride.ride;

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
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(rideService.createRide(request, idempotencyKey));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RideDto.RideResponse> getRide(@PathVariable String id) {
        return ResponseEntity.ok(rideService.getRide(id));
    }

    @GetMapping("/{id}/trip")
    public ResponseEntity<TripDto.TripResponse> getTripForRide(@PathVariable String id) {
        return tripService.getTripByRideId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }
}
