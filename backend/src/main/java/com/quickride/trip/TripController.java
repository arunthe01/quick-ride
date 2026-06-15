package com.quickride.trip;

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

    @PostMapping("/{id}/end")
    public ResponseEntity<TripDto.TripResponse> endTrip(
            @PathVariable String id,
            @RequestBody(required = false) TripDto.EndTripRequest request) {
        TripDto.EndTripRequest body = request != null ? request : new TripDto.EndTripRequest();
        return ResponseEntity.ok(tripService.endTrip(id, body));
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<TripDto.TripResponse> pauseTrip(@PathVariable String id) {
        return ResponseEntity.ok(tripService.pauseTrip(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TripDto.TripResponse> getTrip(@PathVariable String id) {
        return ResponseEntity.ok(tripService.getTrip(id));
    }
}
