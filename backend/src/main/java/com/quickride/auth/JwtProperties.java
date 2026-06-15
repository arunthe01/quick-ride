package com.quickride.auth;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "quickride.jwt")
@Getter
@Setter
public class JwtProperties {
    private String secret = "change-me-in-production-use-long-random-secret-key";
    private long expirationMs = 86_400_000L; // 24h
}
