package com.quickride.rider;

import java.util.Optional;

@FunctionalInterface
public interface RiderAuthRepository {
    Optional<Rider> findByEmailIgnoreCase(String email);
}
