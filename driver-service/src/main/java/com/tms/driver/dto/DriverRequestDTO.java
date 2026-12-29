package com.tms.driver.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DriverRequestDTO(
        @NotBlank(message = "Driver name is required")
        @Size(min = 2, max = 100, message = "Driver name must be between 2 and 100 characters")
        String driverName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Phone must contain 10 to 15 digits with optional leading '+'")
        String phone,

        @NotBlank(message = "Licence number is required")
        @Size(min = 5, max = 40, message = "Licence number must be between 5 and 40 characters")
        String licenceNumber,

        @NotBlank(message = "Licence type is required")
        @Size(min = 2, max = 30, message = "Licence type must be between 2 and 30 characters")
        String licenceType,

        @NotNull(message = "Licence issue date is required")
        LocalDate licenceIssueDate,

        @NotNull(message = "Licence expiry date is required")
        LocalDate licenceExpiryDate,

        @Size(max = 255, message = "Document reference must not exceed 255 characters")
        String documentRef
) {}
