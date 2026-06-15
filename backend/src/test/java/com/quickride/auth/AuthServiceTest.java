package com.quickride.auth;

import com.quickride.auth.dto.AuthDto;
import com.quickride.driver.Driver;
import com.quickride.rider.Rider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthServiceTest {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final Map<String, Rider> ridersByEmail = new HashMap<>();
    private final Map<String, Driver> driversByEmail = new HashMap<>();
    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("test-secret-key-with-enough-bytes-for-hs256-algo");
        properties.setExpirationMs(3600_000L);
        JwtService jwtService = new JwtService(properties);

        authService = new AuthService(
                email -> Optional.ofNullable(ridersByEmail.get(email.toLowerCase())),
                email -> Optional.ofNullable(driversByEmail.get(email.toLowerCase())),
                passwordEncoder,
                jwtService,
                properties);
    }

    @Test
    void loginRiderReturnsToken() {
        String hash = passwordEncoder.encode("demo123");
        ridersByEmail.put(
                "alice@quickride.com",
                Rider.builder()
                        .id("rider-1")
                        .email("alice@quickride.com")
                        .name("Alice")
                        .passwordHash(hash)
                        .region("us-east-1")
                        .build());

        AuthDto.LoginRequest request = new AuthDto.LoginRequest();
        request.setEmail("alice@quickride.com");
        request.setPassword("demo123");

        AuthDto.LoginResponse response = authService.loginRider(request);

        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getUserId()).isEqualTo("rider-1");
        assertThat(response.getRole()).isEqualTo("RIDER");
    }

    @Test
    void loginRiderRejectsBadPassword() {
        ridersByEmail.put(
                "alice@quickride.com",
                Rider.builder()
                        .id("rider-1")
                        .email("alice@quickride.com")
                        .name("Alice")
                        .passwordHash(passwordEncoder.encode("demo123"))
                        .region("us-east-1")
                        .build());

        AuthDto.LoginRequest request = new AuthDto.LoginRequest();
        request.setEmail("alice@quickride.com");
        request.setPassword("wrong");

        assertThatThrownBy(() -> authService.loginRider(request))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void loginDriverReturnsToken() {
        String hash = passwordEncoder.encode("demo123");
        driversByEmail.put(
                "bob@quickride.com",
                Driver.builder()
                        .id("driver-1")
                        .email("bob@quickride.com")
                        .name("Bob")
                        .passwordHash(hash)
                        .region("us-east-1")
                        .build());

        AuthDto.LoginRequest request = new AuthDto.LoginRequest();
        request.setEmail("bob@quickride.com");
        request.setPassword("demo123");

        AuthDto.LoginResponse response = authService.loginDriver(request);

        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getRole()).isEqualTo("DRIVER");
    }
}
