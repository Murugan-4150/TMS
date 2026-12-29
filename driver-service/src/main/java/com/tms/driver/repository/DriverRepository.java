package com.tms.driver.repository;

import com.tms.driver.entity.Driver;
import com.tms.driver.enums.DriverAvailability;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DriverRepository extends JpaRepository<Driver, Long> {

    boolean existsByDriverCode(String driverCode);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPhone(String phone);

    boolean existsByLicenceNumberIgnoreCase(String licenceNumber);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    boolean existsByLicenceNumberIgnoreCaseAndIdNot(String licenceNumber, Long id);

    Page<Driver> findByAvailability(DriverAvailability availability, Pageable pageable);

    @Query("""
            SELECT d FROM Driver d
            WHERE LOWER(d.driverName) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
               OR LOWER(d.email) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
               OR LOWER(d.phone) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
               OR LOWER(d.licenceNumber) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
            """)
    Page<Driver> searchDrivers(@Param("keyword") String keyword, Pageable pageable);
}
