package com.quickride.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class AuthContext {

    private AuthContext() {}

    public static AuthUser requireUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthUser user)) {
            throw new UnauthorizedException("Authentication required");
        }
        return user;
    }

    public static void requireRider(String riderId) {
        AuthUser user = requireUser();
        if (user.role() != UserRole.RIDER || !user.userId().equals(riderId)) {
            throw new ForbiddenException("Rider access denied");
        }
    }

    public static void requireDriver(String driverId) {
        AuthUser user = requireUser();
        if (user.role() != UserRole.DRIVER || !user.userId().equals(driverId)) {
            throw new ForbiddenException("Driver access denied");
        }
    }
}
