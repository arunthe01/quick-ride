package com.quickride.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

public class AuthDto {

    @Data
    public static class LoginRequest {
        @NotBlank @Email
        private String email;

        @NotBlank
        private String password;
    }

    @Data
    public static class LoginResponse {
        private String accessToken;
        private String tokenType;
        private long expiresInMs;
        private String userId;
        private String email;
        private String name;
        private String role;
    }

    @Data
    public static class MeResponse {
        private String userId;
        private String email;
        private String role;
    }
}
