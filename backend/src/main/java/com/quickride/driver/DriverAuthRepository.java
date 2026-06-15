package com.quickride.driver;

import java.util.Optional;

@FunctionalInterface
public interface DriverAuthRepository {
    Optional<Driver> findByEmailIgnoreCase(String email);
}
