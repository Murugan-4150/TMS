package com.tms.vehicle.dto;

import com.tms.vehicle.enums.VehicleStatus;
import jakarta.validation.constraints.NotNull;

public record VehicleStatusUpdateDTO(
        @NotNull(message = "Status is required")
        VehicleStatus status
) {}
