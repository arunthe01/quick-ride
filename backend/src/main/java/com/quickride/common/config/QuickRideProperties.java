package com.quickride.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "quickride")
@Getter
@Setter
public class QuickRideProperties {
    private String region = "us-east-1";
    private double matchRadiusKm = 5.0;
    private long offerTimeoutMs = 15000;
    private double baseFare = 2.50;
    private double perKmRate = 1.20;
    private double perMinuteRate = 0.35;
}
