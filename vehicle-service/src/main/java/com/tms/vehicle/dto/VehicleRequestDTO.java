package com.tms.vehicle.dto;

import com.tms.vehicle.enums.FuelType;
import com.tms.vehicle.enums.VehicleCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VehicleRequestDTO(
        @NotBlank(message = "Registration number is required")
        @Size(min = 5, max = 30, message = "Registration number must be between 5 and 30 characters")
        String registrationNumber,

        @NotNull(message = "Owner ID is required")
        @Positive(message = "Owner ID must be a positive number")
        Long ownerId,

        @NotNull(message = "Vehicle category is required")
        VehicleCategory category,

        @NotBlank(message = "Make/model is required")
        @Size(min = 2, max = 100, message = "Make/model must be between 2 and 100 characters")
        String makeModel,

        @NotNull(message = "Fuel type is required")
        FuelType fuelType,

        @NotNull(message = "Capacity is required")
        @DecimalMin(value = "0.1", message = "Capacity must be at least 0.1 tons")
        @Digits(integer = 8, fraction = 2, message = "Capacity must have up to 8 integer digits and 2 decimals")
        BigDecimal capacityTons,

        @NotNull(message = "Insurance expiry date is required")
        LocalDate insuranceExpiryDate,

        @NotNull(message = "Fitness certificate expiry date is required")
        LocalDate fitnessExpiryDate,

        @NotNull(message = "PUC expiry date is required")
        LocalDate pucExpiryDate
) {}
