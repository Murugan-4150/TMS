package com.tms.vehicle.repository;

import com.tms.vehicle.entity.Vehicle;
import com.tms.vehicle.enums.VehicleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    boolean existsByVehicleCode(String vehicleCode);

    boolean existsByRegistrationNumberIgnoreCase(String registrationNumber);

    boolean existsByRegistrationNumberIgnoreCaseAndIdNot(String registrationNumber, Long id);

    Page<Vehicle> findByOwnerId(Long ownerId, Pageable pageable);

    Page<Vehicle> findByStatus(VehicleStatus status, Pageable pageable);

    Page<Vehicle> findByOwnerIdAndStatus(Long ownerId, VehicleStatus status, Pageable pageable);

    @Query("""
            SELECT v FROM Vehicle v
            WHERE LOWER(v.registrationNumber) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
               OR LOWER(v.makeModel) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
               OR LOWER(v.vehicleCode) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
            """)
    Page<Vehicle> searchVehicles(@Param("keyword") String keyword, Pageable pageable);
}
