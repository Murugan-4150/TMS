package com.tms.driver.service.impl;

import com.tms.driver.dto.DriverAvailabilityUpdateDTO;
import com.tms.driver.dto.DriverEligibilityDTO;
import com.tms.driver.dto.DriverRequestDTO;
import com.tms.driver.dto.DriverResponseDTO;
import com.tms.driver.entity.Driver;
import com.tms.driver.enums.DriverAvailability;
import com.tms.driver.exception.DuplicateResourceException;
import com.tms.driver.exception.InvalidRequestException;
import com.tms.driver.exception.ResourceNotFoundException;
import com.tms.driver.mapper.DriverMapper;
import com.tms.driver.repository.DriverRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverServiceImplTest {

    @Mock
    private DriverRepository driverRepository;

    private DriverServiceImpl driverService;

    @BeforeEach
    void setUp() {
        driverService = new DriverServiceImpl(driverRepository, new DriverMapper());
    }

    @Test
    void createDriver_validRequest_savesAvailableDriverWithCode() {
        DriverRequestDTO req = buildRequest(LocalDate.now(ZoneOffset.UTC).minusYears(2), LocalDate.now(ZoneOffset.UTC).plusYears(3));

        when(driverRepository.existsByEmailIgnoreCase("ravi@tms.com")).thenReturn(false);
        when(driverRepository.existsByPhone("+919876543210")).thenReturn(false);
        when(driverRepository.existsByLicenceNumberIgnoreCase("KA01-20200012345")).thenReturn(false);
        when(driverRepository.existsByDriverCode(anyString())).thenReturn(false);
        when(driverRepository.save(any(Driver.class))).thenAnswer(inv -> {
            Driver d = inv.getArgument(0);
            d.setId(1L);
            d.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            d.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
            return d;
        });

        DriverResponseDTO res = driverService.createDriver(req);

        assertThat(res.id()).isEqualTo(1L);
        assertThat(res.driverCode()).matches("^DRV-[A-F0-9]{8}$");
        assertThat(res.availability()).isEqualTo(DriverAvailability.AVAILABLE);
        assertThat(res.licenceNumber()).isEqualTo("KA01-20200012345");
    }

    @Test
    void createDriver_duplicateLicence_throwsConflict() {
        DriverRequestDTO req = buildRequest(LocalDate.now(ZoneOffset.UTC).minusYears(1), LocalDate.now(ZoneOffset.UTC).plusYears(2));
        when(driverRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(driverRepository.existsByPhone(anyString())).thenReturn(false);
        when(driverRepository.existsByLicenceNumberIgnoreCase("KA01-20200012345")).thenReturn(true);

        assertThatThrownBy(() -> driverService.createDriver(req))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("licence");
        verify(driverRepository, never()).save(any());
    }

    @Test
    void createDriver_expiredLicence_throwsBadRequest() {
        DriverRequestDTO req = buildRequest(LocalDate.now(ZoneOffset.UTC).minusYears(5), LocalDate.now(ZoneOffset.UTC).minusDays(1));

        assertThatThrownBy(() -> driverService.createDriver(req))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("expired");
        verify(driverRepository, never()).save(any());
    }

    @Test
    void createDriver_expiryBeforeIssue_throwsBadRequest() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        DriverRequestDTO req = buildRequest(today, today.minusDays(1));

        assertThatThrownBy(() -> driverService.createDriver(req))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("after issue date");
    }

    @Test
    void getDrivers_withAvailabilityFilter_callsFilteredQuery() {
        when(driverRepository.findByAvailability(eq(DriverAvailability.AVAILABLE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(buildDriver(1L, DriverAvailability.AVAILABLE, LocalDate.now(ZoneOffset.UTC).plusYears(1)))));

        Page<DriverResponseDTO> page = driverService.getDrivers(DriverAvailability.AVAILABLE, 0, 10, "createdAt", "desc");

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getDriverById_missing_throwsNotFound() {
        when(driverRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> driverService.getDriverById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateAvailability_sameState_throwsBadRequest() {
        Driver driver = buildDriver(1L, DriverAvailability.INACTIVE, LocalDate.now(ZoneOffset.UTC).plusYears(1));
        when(driverRepository.findById(1L)).thenReturn(Optional.of(driver));

        assertThatThrownBy(() -> driverService.updateAvailability(1L, new DriverAvailabilityUpdateDTO(DriverAvailability.INACTIVE)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("already INACTIVE");
    }

    @Test
    void updateAvailability_activateWithExpiredLicence_throwsBadRequest() {
        Driver driver = buildDriver(1L, DriverAvailability.INACTIVE, LocalDate.now(ZoneOffset.UTC).minusDays(5));
        when(driverRepository.findById(1L)).thenReturn(Optional.of(driver));

        assertThatThrownBy(() -> driverService.updateAvailability(1L, new DriverAvailabilityUpdateDTO(DriverAvailability.AVAILABLE)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void updateDriver_validRequest_updatesDriver() {
        Driver existing = buildDriver(5L, DriverAvailability.AVAILABLE, LocalDate.now(ZoneOffset.UTC).plusYears(1));
        DriverRequestDTO req = buildRequest(LocalDate.now(ZoneOffset.UTC).minusYears(1), LocalDate.now(ZoneOffset.UTC).plusYears(4));

        when(driverRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(driverRepository.existsByEmailIgnoreCaseAndIdNot(anyString(), eq(5L))).thenReturn(false);
        when(driverRepository.existsByPhoneAndIdNot(anyString(), eq(5L))).thenReturn(false);
        when(driverRepository.existsByLicenceNumberIgnoreCaseAndIdNot(anyString(), eq(5L))).thenReturn(false);
        when(driverRepository.save(any(Driver.class))).thenAnswer(inv -> inv.getArgument(0));

        DriverResponseDTO res = driverService.updateDriver(5L, req);

        assertThat(res.id()).isEqualTo(5L);
        assertThat(res.licenceExpiryDate()).isEqualTo(req.licenceExpiryDate());
    }

    @Test
    void checkEligibility_availableAndValidLicence_returnsEligibleTrue() {
        Driver driver = buildDriver(1L, DriverAvailability.AVAILABLE, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        when(driverRepository.findById(1L)).thenReturn(Optional.of(driver));

        DriverEligibilityDTO res = driverService.checkEligibility(1L);

        assertThat(res.eligible()).isTrue();
        assertThat(res.reasons()).isEmpty();
    }

    @Test
    void checkEligibility_suspendedAndExpired_returnsEligibleFalseWithReasons() {
        Driver driver = buildDriver(1L, DriverAvailability.SUSPENDED, LocalDate.now(ZoneOffset.UTC).minusDays(1));
        when(driverRepository.findById(1L)).thenReturn(Optional.of(driver));

        DriverEligibilityDTO res = driverService.checkEligibility(1L);

        assertThat(res.eligible()).isFalse();
        assertThat(res.reasons()).hasSize(2);
    }

    @Test
    void searchDrivers_blankKeyword_throwsBadRequest() {
        assertThatThrownBy(() -> driverService.searchDrivers("  ", 0, 10, "driverName", "asc"))
                .isInstanceOf(InvalidRequestException.class);
    }

    private DriverRequestDTO buildRequest(LocalDate issue, LocalDate expiry) {
        return new DriverRequestDTO(
                "Ravi Kumar",
                "  Ravi@TMS.com ",
                " +919876543210 ",
                " ka01-20200012345 ",
                " hmv ",
                issue,
                expiry,
                "docs/drivers/ravi-licence.pdf"
        );
    }

    private Driver buildDriver(Long id, DriverAvailability availability, LocalDate expiry) {
        return Driver.builder()
                .id(id)
                .driverCode("DRV-1234ABCD")
                .driverName("Ravi Kumar")
                .email("ravi@tms.com")
                .phone("+919876543210")
                .licenceNumber("KA01-20200012345")
                .licenceType("HMV")
                .licenceIssueDate(LocalDate.now(ZoneOffset.UTC).minusYears(3))
                .licenceExpiryDate(expiry)
                .availability(availability)
                .documentRef("docs/drivers/ravi-licence.pdf")
                .createdAt(LocalDateTime.now(ZoneOffset.UTC))
                .updatedAt(LocalDateTime.now(ZoneOffset.UTC))
                .build();
    }
}
