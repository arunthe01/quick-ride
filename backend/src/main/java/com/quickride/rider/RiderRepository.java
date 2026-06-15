package com.quickride.rider;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RiderRepository extends JpaRepository<Rider, String>, RiderAuthRepository {
}
