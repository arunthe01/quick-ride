package com.quickride.trip;

import com.quickride.auth.AuthContext;
import com.quickride.trip.dto.TripDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/trips")
@RequiredArgsConstructor
public class TripController {

    private final TripService tripService;
    private final TripAuthorization tripAuthorization;

    @PostMapping("/{id}/start")
    public ResponseEntity<TripDto.TripResponse> startTrip(@PathVariable String id) {
        var user = AuthContext.requireUser();
        Trip trip = tripAuthorization.loadTrip(id);
        tripAuthorization.requireDriver(trip, user.userId());
        return ResponseEntity.ok(tripService.startTrip(id));
    }

    @PostMapping("/{id}/end")
    public ResponseEntity<TripDto.TripResponse> endTrip(
            @PathVariable String id,
            @RequestBody(required = false) TripDto.EndTripRequest request) {
        var user = AuthContext.requireUser();
        Trip trip = tripAuthorization.loadTrip(id);
        tripAuthorization.requireDriver(trip, user.userId());
        TripDto.EndTripRequest body = request != null ? request : new TripDto.EndTripRequest();
        return ResponseEntity.ok(tripService.endTrip(id, body));
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<TripDto.TripResponse> pauseTrip(@PathVariable String id) {
        var user = AuthContext.requireUser();
        Trip trip = tripAuthorization.loadTrip(id);
        tripAuthorization.requireDriver(trip, user.userId());
        return ResponseEntity.ok(tripService.pauseTrip(id));
    }

    @PostMapping("/{id}/resume")
    public ResponseEntity<TripDto.TripResponse> resumeTrip(@PathVariable String id) {
        var user = AuthContext.requireUser();
        Trip trip = tripAuthorization.loadTrip(id);
        tripAuthorization.requireDriver(trip, user.userId());
        return ResponseEntity.ok(tripService.resumeTrip(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TripDto.TripResponse> getTrip(@PathVariable String id) {
        var user = AuthContext.requireUser();
        Trip trip = tripAuthorization.loadTrip(id);
        tripAuthorization.requireParticipant(trip, user);
        return ResponseEntity.ok(tripService.getTrip(id));
    }

    @GetMapping("/{id}/receipt")
    public ResponseEntity<TripDto.TripReceiptResponse> getReceipt(@PathVariable String id) {
        var user = AuthContext.requireUser();
        Trip trip = tripAuthorization.loadTrip(id);
        tripAuthorization.requireParticipant(trip, user);
        return ResponseEntity.ok(tripService.getReceipt(id));
    }
}
