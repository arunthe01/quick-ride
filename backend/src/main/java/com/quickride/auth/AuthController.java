package com.quickride.auth;

import com.quickride.auth.dto.AuthDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/rider/login")
    public ResponseEntity<AuthDto.LoginResponse> riderLogin(@Valid @RequestBody AuthDto.LoginRequest request) {
        return ResponseEntity.ok(authService.loginRider(request));
    }

    @PostMapping("/driver/login")
    public ResponseEntity<AuthDto.LoginResponse> driverLogin(@Valid @RequestBody AuthDto.LoginRequest request) {
        return ResponseEntity.ok(authService.loginDriver(request));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDto.MeResponse> me() {
        return ResponseEntity.ok(authService.me(AuthContext.requireUser()));
    }
}
