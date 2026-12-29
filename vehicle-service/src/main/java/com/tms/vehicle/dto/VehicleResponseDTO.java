package com.tms.vehicle.dto;

import com.tms.vehicle.enums.FuelType;
import com.tms.vehicle.enums.VehicleCategory;
import com.tms.vehicle.enums.VehicleStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record VehicleResponseDTO(
        Long id,
        String vehicleCode,
        String registrationNumber,
        Long ownerId,
        VehicleCategory category,
        String makeModel,
        FuelType fuelType,
        BigDecimal capacityTons,
        LocalDate insuranceExpiryDate,
        LocalDate fitnessExpiryDate,
        LocalDate pucExpiryDate,
        VehicleStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
