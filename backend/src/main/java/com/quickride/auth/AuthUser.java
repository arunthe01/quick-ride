package com.quickride.auth;

import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

public record AuthUser(String userId, String email, UserRole role) {

    public List<SimpleGrantedAuthority> authorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
}
