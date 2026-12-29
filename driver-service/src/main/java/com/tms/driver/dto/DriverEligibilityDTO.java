package com.tms.driver.dto;

import com.tms.driver.enums.DriverAvailability;

import java.util.List;

public record DriverEligibilityDTO(
        Long driverId,
        DriverAvailability availability,
        boolean eligible,
        List<String> reasons
) {}
