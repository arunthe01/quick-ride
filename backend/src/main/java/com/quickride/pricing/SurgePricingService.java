package com.quickride.pricing;

import com.quickride.common.config.QuickRideProperties;
import com.quickride.common.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/**
 * Dynamic surge pricing based on demand in a geographic cell (Redis-backed).
 */
@Service
@RequiredArgsConstructor
public class SurgePricingService {

    private static final String SURGE_KEY_PREFIX = "surge:";
    private static final Duration SURGE_TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redis;
    private final QuickRideProperties properties;

    public double calculateSurgeMultiplier(String region, double lat, double lng) {
        String demandKey = SURGE_KEY_PREFIX + region + ":" + gridCell(lat, lng) + ":demand";
        Long demand = redis.opsForValue().increment(demandKey);
        redis.expire(demandKey, SURGE_TTL);
        return multiplierFromDemand(demand);
    }

    private double multiplierFromDemand(Long demand) {
        if (demand == null) {
            return 1.0;
        }
        if (demand > 50) return 2.5;
        if (demand > 30) return 2.0;
        if (demand > 15) return 1.5;
        if (demand > 5) return 1.25;
        return 1.0;
    }

    public BigDecimal calculateFare(double distanceKm, double durationMin, double surgeMultiplier) {
        double amount = (properties.getBaseFare()
                + distanceKm * properties.getPerKmRate()
                + durationMin * properties.getPerMinuteRate()) * surgeMultiplier;
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal estimateFare(double pickupLat, double pickupLng,
                                   double destLat, double destLng, double surgeMultiplier) {
        double distanceKm = GeoUtils.haversineKm(pickupLat, pickupLng, destLat, destLng);
        double durationMin = GeoUtils.estimateDurationMinutes(distanceKm);
        return calculateFare(distanceKm, durationMin, surgeMultiplier);
    }

    private String gridCell(double lat, double lng) {
        return String.format("%.2f:%.2f", Math.floor(lat * 100) / 100, Math.floor(lng * 100) / 100);
    }
}
