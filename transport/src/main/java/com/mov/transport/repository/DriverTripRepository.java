package com.mov.transport.repository;

import com.mov.transport.model.DriverTrip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DriverTripRepository extends JpaRepository<DriverTrip, Long> {
    DriverTrip findFirstByRouteCodeAndActiveTrue(String routeCode);

    @Modifying
    @Query("update DriverTrip t set t.active = false where t.driverEmail = :email and t.active = true")
    void endActive(@Param("email") String email);
}
