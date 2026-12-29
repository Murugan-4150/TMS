package com.tms.driver.dto;

import com.tms.driver.enums.DriverAvailability;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record DriverResponseDTO(
        Long id,
        String driverCode,
        String driverName,
        String email,
        String phone,
        String licenceNumber,
        String licenceType,
        LocalDate licenceIssueDate,
        LocalDate licenceExpiryDate,
        DriverAvailability availability,
        String documentRef,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
