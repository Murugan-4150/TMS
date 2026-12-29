package com.tms.driver.service;

import com.tms.driver.dto.DriverAvailabilityUpdateDTO;
import com.tms.driver.dto.DriverEligibilityDTO;
import com.tms.driver.dto.DriverRequestDTO;
import com.tms.driver.dto.DriverResponseDTO;
import com.tms.driver.enums.DriverAvailability;
import org.springframework.data.domain.Page;

public interface DriverService {

    DriverResponseDTO createDriver(DriverRequestDTO request);

    DriverResponseDTO getDriverById(Long id);

    Page<DriverResponseDTO> getDrivers(DriverAvailability availability, int page, int size, String sortBy, String sortDir);

    DriverResponseDTO updateDriver(Long id, DriverRequestDTO request);

    DriverResponseDTO updateAvailability(Long id, DriverAvailabilityUpdateDTO request);

    Page<DriverResponseDTO> searchDrivers(String keyword, int page, int size, String sortBy, String sortDir);

    DriverEligibilityDTO checkEligibility(Long id);
}
