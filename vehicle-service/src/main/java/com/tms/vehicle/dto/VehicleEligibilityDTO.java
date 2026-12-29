package com.tms.vehicle.dto;

import com.tms.vehicle.enums.VehicleStatus;

import java.util.List;

public record VehicleEligibilityDTO(
        Long vehicleId,
        VehicleStatus status,
        boolean eligible,
        List<String> reasons
) {}
