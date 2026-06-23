package com.quickride.pricing;

import com.quickride.common.config.QuickRideProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SurgePricingServiceTest {

    @Test
    void calculateFare_appliesSurgeMultiplier() {
        QuickRideProperties props = new QuickRideProperties();
        props.setBaseFare(2.50);
        props.setPerKmRate(1.20);
        props.setPerMinuteRate(0.35);

        SurgePricingService service = new SurgePricingService(null, props);

        BigDecimal baseFare = service.calculateFare(10.0, 20.0, 1.0);
        BigDecimal surgedFare = service.calculateFare(10.0, 20.0, 1.5);

        assertTrue(surgedFare.compareTo(baseFare) > 0);
    }
}
