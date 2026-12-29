package com.tms.driver.mapper;

import com.tms.driver.dto.DriverRequestDTO;
import com.tms.driver.dto.DriverResponseDTO;
import com.tms.driver.entity.Driver;
import com.tms.driver.enums.DriverAvailability;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class DriverMapper {

    public Driver toEntity(DriverRequestDTO dto, String driverCode) {
        return Driver.builder()
                .driverCode(driverCode)
                .driverName(trim(dto.driverName()))
                .email(normalizeEmail(dto.email()))
                .phone(trim(dto.phone()))
                .licenceNumber(normalizeLicence(dto.licenceNumber()))
                .licenceType(normalizeLicence(dto.licenceType()))
                .licenceIssueDate(dto.licenceIssueDate())
                .licenceExpiryDate(dto.licenceExpiryDate())
                .availability(DriverAvailability.AVAILABLE)
                .documentRef(blankToNull(dto.documentRef()))
                .build();
    }

    public void updateEntity(DriverRequestDTO dto, Driver driver) {
        driver.setDriverName(trim(dto.driverName()));
        driver.setEmail(normalizeEmail(dto.email()));
        driver.setPhone(trim(dto.phone()));
        driver.setLicenceNumber(normalizeLicence(dto.licenceNumber()));
        driver.setLicenceType(normalizeLicence(dto.licenceType()));
        driver.setLicenceIssueDate(dto.licenceIssueDate());
        driver.setLicenceExpiryDate(dto.licenceExpiryDate());
        driver.setDocumentRef(blankToNull(dto.documentRef()));
    }

    public DriverResponseDTO toResponse(Driver d) {
        return new DriverResponseDTO(
                d.getId(),
                d.getDriverCode(),
                d.getDriverName(),
                d.getEmail(),
                d.getPhone(),
                d.getLicenceNumber(),
                d.getLicenceType(),
                d.getLicenceIssueDate(),
                d.getLicenceExpiryDate(),
                d.getAvailability(),
                d.getDocumentRef(),
                d.getCreatedAt(),
                d.getUpdatedAt()
        );
    }

    public String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public String normalizeLicence(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    public String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
