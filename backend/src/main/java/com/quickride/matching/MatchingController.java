package com.quickride.matching;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/matching")
@RequiredArgsConstructor
public class MatchingController {

    private final DriverMatchingService matchingService;

    @GetMapping("/nearby")
    public ResponseEntity<List<Map<String, Object>>> getNearbyDrivers(
            @RequestParam String region,
            @RequestParam double lat,
            @RequestParam double lng) {
        return ResponseEntity.ok(matchingService.getNearbyDrivers(region, lat, lng));
    }
}
