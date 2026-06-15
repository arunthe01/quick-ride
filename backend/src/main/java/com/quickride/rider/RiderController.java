package com.quickride.rider;

import com.quickride.trip.TripHistoryService;
import com.quickride.trip.dto.TripDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/riders")
@RequiredArgsConstructor
public class RiderController {

    private final TripHistoryService tripHistoryService;

    @GetMapping("/{id}/trip-history")
    public List<TripDto.TripHistoryItem> getTripHistory(@PathVariable String id) {
        return tripHistoryService.getRiderHistory(id);
    }
}
