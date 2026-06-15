package com.quickride.driver;

import com.quickride.common.domain.DriverStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, String> {

    Optional<Driver> findByEmailIgnoreCase(String email);

    @Query("SELECT d FROM Driver d WHERE d.region = :region AND d.status = :status AND d.latitude IS NOT NULL AND d.longitude IS NOT NULL")
    List<Driver> findAvailableWithLocation(
        @Param("region") String region,
        @Param("status") DriverStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Driver d WHERE d.id = :id")
    Optional<Driver> findByIdForUpdate(@Param("id") String id);

    @Modifying
    @Query("UPDATE Driver d SET d.status = :newStatus WHERE d.id = :id AND d.status = :expectedStatus")
    int updateStatusIf(
            @Param("id") String id,
            @Param("expectedStatus") DriverStatus expectedStatus,
            @Param("newStatus") DriverStatus newStatus);
}
