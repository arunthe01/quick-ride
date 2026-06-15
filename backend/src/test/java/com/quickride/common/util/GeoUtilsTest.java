package com.quickride.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoUtilsTest {

    @Test
    void haversineKm_samePoint_returnsZero() {
        assertEquals(0.0, GeoUtils.haversineKm(40.7128, -74.0060, 40.7128, -74.0060), 0.001);
    }

    @Test
    void haversineKm_nycToNearby_isSmallDistance() {
        double distance = GeoUtils.haversineKm(40.7128, -74.0060, 40.7200, -74.0100);
        assertTrue(distance > 0 && distance < 2);
    }
}
