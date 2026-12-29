package com.tms.driver.entity;

import com.tms.driver.enums.DriverAvailability;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "drivers",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_drivers_driver_code", columnNames = "driver_code"),
                @UniqueConstraint(name = "uk_drivers_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_drivers_phone", columnNames = "phone"),
                @UniqueConstraint(name = "uk_drivers_licence_number", columnNames = "licence_number")
        },
        indexes = {
                @Index(name = "idx_drivers_driver_name", columnList = "driver_name"),
                @Index(name = "idx_drivers_availability", columnList = "availability")
        }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Driver {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "driver_code", nullable = false, updatable = false, length = 30)
    private String driverCode;

    @Column(name = "driver_name", nullable = false, length = 100)
    private String driverName;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "phone", nullable = false, length = 15)
    private String phone;

    @Column(name = "licence_number", nullable = false, length = 40)
    private String licenceNumber;

    @Column(name = "licence_type", nullable = false, length = 30)
    private String licenceType;

    @Column(name = "licence_issue_date", nullable = false)
    private LocalDate licenceIssueDate;

    @Column(name = "licence_expiry_date", nullable = false)
    private LocalDate licenceExpiryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "availability", nullable = false, length = 20)
    private DriverAvailability availability;

    @Column(name = "document_ref", length = 255)
    private String documentRef;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
