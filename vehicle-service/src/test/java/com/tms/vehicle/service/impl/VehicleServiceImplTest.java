package com.tms.vehicle.service.impl;

import com.tms.vehicle.client.OwnerServiceClient;
import com.tms.vehicle.dto.VehicleEligibilityDTO;
import com.tms.vehicle.dto.VehicleRequestDTO;
import com.tms.vehicle.dto.VehicleResponseDTO;
import com.tms.vehicle.dto.VehicleStatusUpdateDTO;
import com.tms.vehicle.entity.Vehicle;
import com.tms.vehicle.enums.FuelType;
import com.tms.vehicle.enums.VehicleCategory;
import com.tms.vehicle.enums.VehicleStatus;
import com.tms.vehicle.exception.DuplicateResourceException;
import com.tms.vehicle.exception.InvalidRequestException;
import com.tms.vehicle.exception.ResourceNotFoundException;
import com.tms.vehicle.mapper.VehicleMapper;
import com.tms.vehicle.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceImplTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private OwnerServiceClient ownerServiceClient;

    private VehicleServiceImpl vehicleService;

    @BeforeEach
    void setUp() {
        vehicleService = new VehicleServiceImpl(vehicleRepository, new VehicleMapper(), ownerServiceClient);
    }

    @Test
    void createVehicle_validRequest_validatesOwnerAndSavesVehicle() {
        VehicleRequestDTO req = buildRequest(1L, LocalDate.now(ZoneOffset.UTC).plusMonths(6));

        when(vehicleRepository.existsByRegistrationNumberIgnoreCase("KA01AB1234")).thenReturn(false);
        when(vehicleRepository.existsByVehicleCode(anyString())).thenReturn(false);
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> {
            Vehicle v = inv.getArgument(0);
            v.setId(1L);
            v.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            v.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
            return v;
        });

        VehicleResponseDTO res = vehicleService.createVehicle(req);

        verify(ownerServiceClient).validateActiveOwner(1L);
        assertThat(res.id()).isEqualTo(1L);
        assertThat(res.vehicleCode()).matches("^VEH-[A-F0-9]{8}$");
        assertThat(res.registrationNumber()).isEqualTo("KA01AB1234");
        assertThat(res.status()).isEqualTo(VehicleStatus.AVAILABLE);
    }

    @Test
    void createVehicle_duplicateRegistration_throwsConflictWithoutCallingOwnerService() {
        VehicleRequestDTO req = buildRequest(1L, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        when(vehicleRepository.existsByRegistrationNumberIgnoreCase("KA01AB1234")).thenReturn(true);

        assertThatThrownBy(() -> vehicleService.createVehicle(req))
                .isInstanceOf(DuplicateResourceException.class);
        verify(ownerServiceClient, never()).validateActiveOwner(any());
        verify(vehicleRepository, never()).save(any());
    }

    @Test
    void createVehicle_expiredDocument_throwsBadRequest() {
        VehicleRequestDTO req = buildRequest(1L, LocalDate.now(ZoneOffset.UTC).minusDays(1));

        assertThatThrownBy(() -> vehicleService.createVehicle(req))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Insurance expired");
        verify(ownerServiceClient, never()).validateActiveOwner(any());
    }

    @Test
    void createVehicle_inactiveOwner_propagatesInvalidRequest() {
        VehicleRequestDTO req = buildRequest(2L, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        when(vehicleRepository.existsByRegistrationNumberIgnoreCase("KA01AB1234")).thenReturn(false);
        doThrow(new InvalidRequestException("Owner with id 2 is not ACTIVE"))
                .when(ownerServiceClient).validateActiveOwner(2L);

        assertThatThrownBy(() -> vehicleService.createVehicle(req))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("not ACTIVE");
        verify(vehicleRepository, never()).save(any());
    }

    @Test
    void getVehicles_byOwnerAndStatus_usesCombinedFilter() {
        Vehicle v = buildVehicle(1L, 10L, VehicleStatus.AVAILABLE, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        when(vehicleRepository.findByOwnerIdAndStatus(eq(10L), eq(VehicleStatus.AVAILABLE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(v)));

        Page<VehicleResponseDTO> page = vehicleService.getVehicles(10L, VehicleStatus.AVAILABLE, 0, 10, "createdAt", "desc");

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void updateVehicle_sameOwner_doesNotCallOwnerService() {
        Vehicle existing = buildVehicle(1L, 10L, VehicleStatus.AVAILABLE, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        VehicleRequestDTO req = buildRequest(10L, LocalDate.now(ZoneOffset.UTC).plusYears(1));

        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(vehicleRepository.existsByRegistrationNumberIgnoreCaseAndIdNot("KA01AB1234", 1L)).thenReturn(false);
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        vehicleService.updateVehicle(1L, req);

        verify(ownerServiceClient, never()).validateActiveOwner(any());
    }

    @Test
    void updateVehicle_differentOwner_validatesNewOwner() {
        Vehicle existing = buildVehicle(1L, 10L, VehicleStatus.AVAILABLE, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        VehicleRequestDTO req = buildRequest(20L, LocalDate.now(ZoneOffset.UTC).plusYears(1));

        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(vehicleRepository.existsByRegistrationNumberIgnoreCaseAndIdNot("KA01AB1234", 1L)).thenReturn(false);
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        vehicleService.updateVehicle(1L, req);

        verify(ownerServiceClient).validateActiveOwner(20L);
    }

    @Test
    void updateStatus_sameStatus_throwsBadRequest() {
        Vehicle existing = buildVehicle(1L, 10L, VehicleStatus.UNDER_MAINTENANCE, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> vehicleService.updateStatus(1L, new VehicleStatusUpdateDTO(VehicleStatus.UNDER_MAINTENANCE)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("already UNDER_MAINTENANCE");
    }

    @Test
    void updateStatus_activateWithExpiredDoc_throwsBadRequest() {
        Vehicle existing = buildVehicle(1L, 10L, VehicleStatus.UNDER_MAINTENANCE, LocalDate.now(ZoneOffset.UTC).minusDays(2));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> vehicleService.updateStatus(1L, new VehicleStatusUpdateDTO(VehicleStatus.AVAILABLE)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("expired documents");
    }

    @Test
    void checkEligibility_availableAndValidDocs_returnsTrue() {
        Vehicle v = buildVehicle(1L, 10L, VehicleStatus.AVAILABLE, LocalDate.now(ZoneOffset.UTC).plusMonths(6));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(v));

        VehicleEligibilityDTO res = vehicleService.checkEligibility(1L);

        assertThat(res.eligible()).isTrue();
        assertThat(res.reasons()).isEmpty();
    }

    @Test
    void checkEligibility_underMaintenanceAndExpiredDoc_returnsFalseWithReasons() {
        Vehicle v = buildVehicle(1L, 10L, VehicleStatus.UNDER_MAINTENANCE, LocalDate.now(ZoneOffset.UTC).minusDays(1));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(v));

        VehicleEligibilityDTO res = vehicleService.checkEligibility(1L);

        assertThat(res.eligible()).isFalse();
        assertThat(res.reasons()).hasSize(2);
    }

    @Test
    void getVehicleById_missing_throwsNotFound() {
        when(vehicleRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vehicleService.getVehicleById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void searchVehicles_blankKeyword_throwsBadRequest() {
        assertThatThrownBy(() -> vehicleService.searchVehicles("  ", 0, 10, "registrationNumber", "asc"))
                .isInstanceOf(InvalidRequestException.class);
    }

    private VehicleRequestDTO buildRequest(Long ownerId, LocalDate insuranceExpiry) {
        LocalDate future = LocalDate.now(ZoneOffset.UTC).plusYears(1);
        return new VehicleRequestDTO(
                " ka01ab1234 ",
                ownerId,
                VehicleCategory.TRUCK,
                "Tata Prima 5530.S",
                FuelType.DIESEL,
                new BigDecimal("28.50"),
                insuranceExpiry,
                future,
                future
        );
    }

    private Vehicle buildVehicle(Long id, Long ownerId, VehicleStatus status, LocalDate insuranceExpiry) {
        LocalDate future = LocalDate.now(ZoneOffset.UTC).plusYears(1);
        return Vehicle.builder()
                .id(id)
                .vehicleCode("VEH-1234ABCD")
                .registrationNumber("KA01AB1234")
                .ownerId(ownerId)
                .category(VehicleCategory.TRUCK)
                .makeModel("Tata Prima 5530.S")
                .fuelType(FuelType.DIESEL)
                .capacityTons(new BigDecimal("28.50"))
                .insuranceExpiryDate(insuranceExpiry)
                .fitnessExpiryDate(future)
                .pucExpiryDate(future)
                .status(status)
                .createdAt(LocalDateTime.now(ZoneOffset.UTC))
                .updatedAt(LocalDateTime.now(ZoneOffset.UTC))
                .build();
    }
}
