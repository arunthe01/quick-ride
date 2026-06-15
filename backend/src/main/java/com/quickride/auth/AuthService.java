package com.quickride.auth;

import com.quickride.auth.dto.AuthDto;
import com.quickride.driver.Driver;
import com.quickride.driver.DriverAuthRepository;
import com.quickride.rider.Rider;
import com.quickride.rider.RiderAuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final RiderAuthRepository riderRepository;
    private final DriverAuthRepository driverRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    @Transactional(readOnly = true)
    public AuthDto.LoginResponse loginRider(AuthDto.LoginRequest request) {
        Rider rider = riderRepository.findByEmailIgnoreCase(request.getEmail())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), rider.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        return buildResponse(
                new AuthUser(rider.getId(), rider.getEmail(), UserRole.RIDER),
                rider.getName());
    }

    @Transactional(readOnly = true)
    public AuthDto.LoginResponse loginDriver(AuthDto.LoginRequest request) {
        Driver driver = driverRepository.findByEmailIgnoreCase(request.getEmail())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), driver.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        return buildResponse(
                new AuthUser(driver.getId(), driver.getEmail(), UserRole.DRIVER),
                driver.getName());
    }

    public AuthDto.MeResponse me(AuthUser user) {
        AuthDto.MeResponse response = new AuthDto.MeResponse();
        response.setUserId(user.userId());
        response.setEmail(user.email());
        response.setRole(user.role().name());
        return response;
    }

    private AuthDto.LoginResponse buildResponse(AuthUser user, String name) {
        AuthDto.LoginResponse response = new AuthDto.LoginResponse();
        response.setAccessToken(jwtService.generateToken(user));
        response.setTokenType("Bearer");
        response.setExpiresInMs(jwtProperties.getExpirationMs());
        response.setUserId(user.userId());
        response.setEmail(user.email());
        response.setName(name);
        response.setRole(user.role().name());
        return response;
    }
}
