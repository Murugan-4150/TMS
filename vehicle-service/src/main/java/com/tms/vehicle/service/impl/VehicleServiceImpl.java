package com.tms.vehicle.service.impl;

import com.tms.vehicle.client.OwnerServiceClient;
import com.tms.vehicle.dto.VehicleEligibilityDTO;
import com.tms.vehicle.dto.VehicleRequestDTO;
import com.tms.vehicle.dto.VehicleResponseDTO;
import com.tms.vehicle.dto.VehicleStatusUpdateDTO;
import com.tms.vehicle.entity.Vehicle;
import com.tms.vehicle.enums.VehicleStatus;
import com.tms.vehicle.exception.DuplicateResourceException;
import com.tms.vehicle.exception.InvalidRequestException;
import com.tms.vehicle.exception.ResourceNotFoundException;
import com.tms.vehicle.mapper.VehicleMapper;
import com.tms.vehicle.repository.VehicleRepository;
import com.tms.vehicle.service.VehicleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VehicleServiceImpl implements VehicleService {

    private static final String CODE_PREFIX = "VEH-";
    private static final int MAX_CODE_ATTEMPTS = 5;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "vehicleCode", "registrationNumber", "ownerId", "category",
            "fuelType", "capacityTons", "status", "createdAt", "updatedAt"
    );

    private static final Set<VehicleStatus> ACTIVE_STATES = EnumSet.of(
            VehicleStatus.AVAILABLE, VehicleStatus.ASSIGNED, VehicleStatus.IN_TRIP
    );

    private final VehicleRepository vehicleRepository;
    private final VehicleMapper vehicleMapper;
    private final OwnerServiceClient ownerServiceClient;

    @Override
    @Transactional
    public VehicleResponseDTO createVehicle(VehicleRequestDTO request) {
        String regNo = vehicleMapper.normalizeRegistration(request.registrationNumber());
        if (vehicleRepository.existsByRegistrationNumberIgnoreCase(regNo)) {
            throw new DuplicateResourceException("A vehicle with this registration number already exists");
        }

        List<String> expiredDocs = findExpiredDocuments(
                request.insuranceExpiryDate(), request.fitnessExpiryDate(), request.pucExpiryDate());
        if (!expiredDocs.isEmpty()) {
            throw new InvalidRequestException("Cannot register vehicle with expired documents: " + String.join(", ", expiredDocs));
        }

        ownerServiceClient.validateActiveOwner(request.ownerId());

        Vehicle saved = vehicleRepository.save(vehicleMapper.toEntity(request, generateVehicleCode()));
        log.info("Registered vehicle id={} code={} ownerId={}", saved.getId(), saved.getVehicleCode(), saved.getOwnerId());
        return vehicleMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleResponseDTO getVehicleById(Long id) {
        return vehicleMapper.toResponse(findVehicleOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VehicleResponseDTO> getVehicles(
            Long ownerId,
            VehicleStatus status,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        Page<Vehicle> vehicles;
        if (ownerId != null && status != null) {
            vehicles = vehicleRepository.findByOwnerIdAndStatus(ownerId, status, pageable);
        } else if (ownerId != null) {
            vehicles = vehicleRepository.findByOwnerId(ownerId, pageable);
        } else if (status != null) {
            vehicles = vehicleRepository.findByStatus(status, pageable);
        } else {
            vehicles = vehicleRepository.findAll(pageable);
        }
        return vehicles.map(vehicleMapper::toResponse);
    }

    @Override
    @Transactional
    public VehicleResponseDTO updateVehicle(Long id, VehicleRequestDTO request) {
        Vehicle existing = findVehicleOrThrow(id);
        String regNo = vehicleMapper.normalizeRegistration(request.registrationNumber());

        if (vehicleRepository.existsByRegistrationNumberIgnoreCaseAndIdNot(regNo, id)) {
            throw new DuplicateResourceException("Another vehicle with this registration number already exists");
        }

        if (ACTIVE_STATES.contains(existing.getStatus())) {
            List<String> expiredDocs = findExpiredDocuments(
                    request.insuranceExpiryDate(), request.fitnessExpiryDate(), request.pucExpiryDate());
            if (!expiredDocs.isEmpty()) {
                throw new InvalidRequestException("Active vehicle cannot have expired documents: " + String.join(", ", expiredDocs));
            }
        }

        if (!existing.getOwnerId().equals(request.ownerId())) {
            ownerServiceClient.validateActiveOwner(request.ownerId());
        }

        vehicleMapper.updateEntity(request, existing);
        Vehicle updated = vehicleRepository.save(existing);
        log.info("Updated vehicle id={} code={} ownerId={}", updated.getId(), updated.getVehicleCode(), updated.getOwnerId());
        return vehicleMapper.toResponse(updated);
    }

    @Override
    @Transactional
    public VehicleResponseDTO updateStatus(Long id, VehicleStatusUpdateDTO request) {
        if (request == null || request.status() == null) {
            throw new InvalidRequestException("Status must not be null");
        }

        Vehicle vehicle = findVehicleOrThrow(id);
        VehicleStatus current = vehicle.getStatus();
        VehicleStatus target = request.status();

        if (current == target) {
            throw new InvalidRequestException("Vehicle with id " + id + " is already " + target);
        }
        if (ACTIVE_STATES.contains(target)) {
            List<String> expiredDocs = findExpiredDocuments(
                    vehicle.getInsuranceExpiryDate(), vehicle.getFitnessExpiryDate(), vehicle.getPucExpiryDate());
            if (!expiredDocs.isEmpty()) {
                throw new InvalidRequestException("Cannot set vehicle to " + target + " due to expired documents: " + String.join(", ", expiredDocs));
            }
        }

        vehicle.setStatus(target);
        Vehicle updated = vehicleRepository.save(vehicle);
        log.info("Changed status for vehicle id={} from {} to {}", updated.getId(), current, target);
        return vehicleMapper.toResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VehicleResponseDTO> searchVehicles(String keyword, int page, int size, String sortBy, String sortDir) {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new InvalidRequestException("Search keyword must not be blank");
        }
        String escaped = keyword.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return vehicleRepository.searchVehicles(escaped, buildPageable(page, size, sortBy, sortDir))
                .map(vehicleMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleEligibilityDTO checkEligibility(Long id) {
        Vehicle vehicle = findVehicleOrThrow(id);
        List<String> reasons = new ArrayList<>();

        if (vehicle.getStatus() != VehicleStatus.AVAILABLE) {
            reasons.add("Vehicle is currently " + vehicle.getStatus());
        }
        reasons.addAll(findExpiredDocuments(
                vehicle.getInsuranceExpiryDate(), vehicle.getFitnessExpiryDate(), vehicle.getPucExpiryDate()));

        return new VehicleEligibilityDTO(vehicle.getId(), vehicle.getStatus(), reasons.isEmpty(), reasons);
    }

    private Vehicle findVehicleOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Vehicle id must be a positive number");
        }
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
    }

    private List<String> findExpiredDocuments(LocalDate insurance, LocalDate fitness, LocalDate puc) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<String> expired = new ArrayList<>();
        if (insurance.isBefore(today)) expired.add("Insurance expired on " + insurance);
        if (fitness.isBefore(today)) expired.add("Fitness certificate expired on " + fitness);
        if (puc.isBefore(today)) expired.add("PUC expired on " + puc);
        return expired;
    }

    private String generateVehicleCode() {
        for (int i = 0; i < MAX_CODE_ATTEMPTS; i++) {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
            String candidate = CODE_PREFIX + suffix;
            if (!vehicleRepository.existsByVehicleCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique vehicle code");
    }

    private Pageable buildPageable(int page, int size, String sortBy, String sortDir) {
        if (page < 0) {
            throw new InvalidRequestException("Page index must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (sortBy == null || !ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new InvalidRequestException("Invalid sortBy field '" + sortBy + "'");
        }
        Sort.Direction direction;
        if ("asc".equalsIgnoreCase(sortDir)) {
            direction = Sort.Direction.ASC;
        } else if ("desc".equalsIgnoreCase(sortDir)) {
            direction = Sort.Direction.DESC;
        } else {
            throw new InvalidRequestException("Invalid sortDir '" + sortDir + "'. Allowed values: asc, desc");
        }
        return PageRequest.of(page, size, Sort.by(direction, sortBy));
    }
}
