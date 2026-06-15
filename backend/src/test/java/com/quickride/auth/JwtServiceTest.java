package com.quickride.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("test-secret-key-with-enough-bytes-for-hs256-algo");
        jwtService = new JwtService(properties);
    }

    @Test
    void generatesAndParsesRiderToken() {
        AuthUser user = new AuthUser("user-1", "alice@quickride.com", UserRole.RIDER);

        String token = jwtService.generateToken(user);
        AuthUser parsed = jwtService.parseToken(token);

        assertThat(parsed.userId()).isEqualTo("user-1");
        assertThat(parsed.email()).isEqualTo("alice@quickride.com");
        assertThat(parsed.role()).isEqualTo(UserRole.RIDER);
    }

    @Test
    void generatesAndParsesDriverToken() {
        AuthUser user = new AuthUser("driver-1", "bob@quickride.com", UserRole.DRIVER);

        String token = jwtService.generateToken(user);
        AuthUser parsed = jwtService.parseToken(token);

        assertThat(parsed.userId()).isEqualTo("driver-1");
        assertThat(parsed.role()).isEqualTo(UserRole.DRIVER);
    }
}
