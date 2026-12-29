package com.tms.vehicle.mapper;

import com.tms.vehicle.dto.VehicleRequestDTO;
import com.tms.vehicle.dto.VehicleResponseDTO;
import com.tms.vehicle.entity.Vehicle;
import com.tms.vehicle.enums.VehicleStatus;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class VehicleMapper {

    public Vehicle toEntity(VehicleRequestDTO dto, String vehicleCode) {
        return Vehicle.builder()
                .vehicleCode(vehicleCode)
                .registrationNumber(normalizeRegistration(dto.registrationNumber()))
                .ownerId(dto.ownerId())
                .category(dto.category())
                .makeModel(dto.makeModel().trim())
                .fuelType(dto.fuelType())
                .capacityTons(dto.capacityTons())
                .insuranceExpiryDate(dto.insuranceExpiryDate())
                .fitnessExpiryDate(dto.fitnessExpiryDate())
                .pucExpiryDate(dto.pucExpiryDate())
                .status(VehicleStatus.AVAILABLE)
                .build();
    }

    public void updateEntity(VehicleRequestDTO dto, Vehicle vehicle) {
        vehicle.setRegistrationNumber(normalizeRegistration(dto.registrationNumber()));
        vehicle.setOwnerId(dto.ownerId());
        vehicle.setCategory(dto.category());
        vehicle.setMakeModel(dto.makeModel().trim());
        vehicle.setFuelType(dto.fuelType());
        vehicle.setCapacityTons(dto.capacityTons());
        vehicle.setInsuranceExpiryDate(dto.insuranceExpiryDate());
        vehicle.setFitnessExpiryDate(dto.fitnessExpiryDate());
        vehicle.setPucExpiryDate(dto.pucExpiryDate());
    }

    public VehicleResponseDTO toResponse(Vehicle v) {
        return new VehicleResponseDTO(
                v.getId(),
                v.getVehicleCode(),
                v.getRegistrationNumber(),
                v.getOwnerId(),
                v.getCategory(),
                v.getMakeModel(),
                v.getFuelType(),
                v.getCapacityTons(),
                v.getInsuranceExpiryDate(),
                v.getFitnessExpiryDate(),
                v.getPucExpiryDate(),
                v.getStatus(),
                v.getCreatedAt(),
                v.getUpdatedAt()
        );
    }

    public String normalizeRegistration(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }
}
