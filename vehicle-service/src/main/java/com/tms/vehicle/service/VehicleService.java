package com.tms.vehicle.service;

import com.tms.vehicle.dto.VehicleEligibilityDTO;
import com.tms.vehicle.dto.VehicleRequestDTO;
import com.tms.vehicle.dto.VehicleResponseDTO;
import com.tms.vehicle.dto.VehicleStatusUpdateDTO;
import com.tms.vehicle.enums.VehicleStatus;
import org.springframework.data.domain.Page;

public interface VehicleService {

    VehicleResponseDTO createVehicle(VehicleRequestDTO request);

    VehicleResponseDTO getVehicleById(Long id);

    Page<VehicleResponseDTO> getVehicles(Long ownerId, VehicleStatus status, int page, int size, String sortBy, String sortDir);

    VehicleResponseDTO updateVehicle(Long id, VehicleRequestDTO request);

    VehicleResponseDTO updateStatus(Long id, VehicleStatusUpdateDTO request);

    Page<VehicleResponseDTO> searchVehicles(String keyword, int page, int size, String sortBy, String sortDir);

    VehicleEligibilityDTO checkEligibility(Long id);
}
