package com.quickride.auth;

import com.quickride.driver.DriverAuthRepository;
import com.quickride.driver.DriverRepository;
import com.quickride.rider.RiderAuthRepository;
import com.quickride.rider.RiderRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AuthRepositoryConfig {

    @Bean
    RiderAuthRepository riderAuthRepository(RiderRepository riderRepository) {
        return riderRepository::findByEmailIgnoreCase;
    }

    @Bean
    DriverAuthRepository driverAuthRepository(DriverRepository driverRepository) {
        return driverRepository::findByEmailIgnoreCase;
    }
}
