package com.tms.driver.dto;

import com.tms.driver.enums.DriverAvailability;
import jakarta.validation.constraints.NotNull;

public record DriverAvailabilityUpdateDTO(
        @NotNull(message = "Availability is required")
        DriverAvailability availability
) {}
