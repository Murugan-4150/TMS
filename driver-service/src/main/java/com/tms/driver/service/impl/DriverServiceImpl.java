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
import com.tms.driver.service.DriverService;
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
public class DriverServiceImpl implements DriverService {

    private static final String CODE_PREFIX = "DRV-";
    private static final int MAX_CODE_ATTEMPTS = 5;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "driverCode", "driverName", "licenceType", "licenceExpiryDate", "availability", "createdAt", "updatedAt"
    );

    private static final Set<DriverAvailability> ACTIVE_STATES = EnumSet.of(
            DriverAvailability.AVAILABLE, DriverAvailability.ASSIGNED, DriverAvailability.ON_DUTY
    );

    private final DriverRepository driverRepository;
    private final DriverMapper driverMapper;

    @Override
    @Transactional
    public DriverResponseDTO createDriver(DriverRequestDTO request) {
        validateLicenceDates(request.licenceIssueDate(), request.licenceExpiryDate(), true);

        String email = driverMapper.normalizeEmail(request.email());
        String phone = driverMapper.trim(request.phone());
        String licence = driverMapper.normalizeLicence(request.licenceNumber());

        if (driverRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("A driver with this email already exists");
        }
        if (driverRepository.existsByPhone(phone)) {
            throw new DuplicateResourceException("A driver with this phone number already exists");
        }
        if (driverRepository.existsByLicenceNumberIgnoreCase(licence)) {
            throw new DuplicateResourceException("A driver with this licence number already exists");
        }

        Driver saved = driverRepository.save(driverMapper.toEntity(request, generateDriverCode()));
        log.info("Registered driver id={} code={}", saved.getId(), saved.getDriverCode());
        return driverMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DriverResponseDTO getDriverById(Long id) {
        return driverMapper.toResponse(findDriverOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DriverResponseDTO> getDrivers(
            DriverAvailability availability,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        Page<Driver> drivers = (availability != null)
                ? driverRepository.findByAvailability(availability, pageable)
                : driverRepository.findAll(pageable);
        return drivers.map(driverMapper::toResponse);
    }

    @Override
    @Transactional
    public DriverResponseDTO updateDriver(Long id, DriverRequestDTO request) {
        Driver existing = findDriverOrThrow(id);
        validateLicenceDates(request.licenceIssueDate(), request.licenceExpiryDate(), ACTIVE_STATES.contains(existing.getAvailability()));

        String email = driverMapper.normalizeEmail(request.email());
        String phone = driverMapper.trim(request.phone());
        String licence = driverMapper.normalizeLicence(request.licenceNumber());

        if (driverRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateResourceException("Another driver with this email already exists");
        }
        if (driverRepository.existsByPhoneAndIdNot(phone, id)) {
            throw new DuplicateResourceException("Another driver with this phone number already exists");
        }
        if (driverRepository.existsByLicenceNumberIgnoreCaseAndIdNot(licence, id)) {
            throw new DuplicateResourceException("Another driver with this licence number already exists");
        }

        driverMapper.updateEntity(request, existing);
        Driver updated = driverRepository.save(existing);
        log.info("Updated driver id={} code={}", updated.getId(), updated.getDriverCode());
        return driverMapper.toResponse(updated);
    }

    @Override
    @Transactional
    public DriverResponseDTO updateAvailability(Long id, DriverAvailabilityUpdateDTO request) {
        if (request == null || request.availability() == null) {
            throw new InvalidRequestException("Availability must not be null");
        }

        Driver driver = findDriverOrThrow(id);
        DriverAvailability current = driver.getAvailability();
        DriverAvailability target = request.availability();

        if (current == target) {
            throw new InvalidRequestException("Driver with id " + id + " is already " + target);
        }
        if (ACTIVE_STATES.contains(target) && isLicenceExpired(driver.getLicenceExpiryDate())) {
            throw new InvalidRequestException("Cannot set driver to " + target + " because the licence is expired");
        }

        driver.setAvailability(target);
        Driver updated = driverRepository.save(driver);
        log.info("Changed availability for driver id={} from {} to {}", updated.getId(), current, target);
        return driverMapper.toResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DriverResponseDTO> searchDrivers(String keyword, int page, int size, String sortBy, String sortDir) {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new InvalidRequestException("Search keyword must not be blank");
        }
        String escaped = keyword.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return driverRepository.searchDrivers(escaped, buildPageable(page, size, sortBy, sortDir))
                .map(driverMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public DriverEligibilityDTO checkEligibility(Long id) {
        Driver driver = findDriverOrThrow(id);
        List<String> reasons = new ArrayList<>();

        if (driver.getAvailability() != DriverAvailability.AVAILABLE) {
            reasons.add("Driver is currently " + driver.getAvailability());
        }
        if (isLicenceExpired(driver.getLicenceExpiryDate())) {
            reasons.add("Driver licence expired on " + driver.getLicenceExpiryDate());
        }

        return new DriverEligibilityDTO(driver.getId(), driver.getAvailability(), reasons.isEmpty(), reasons);
    }

    private Driver findDriverOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Driver id must be a positive number");
        }
        return driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found with id: " + id));
    }

    private void validateLicenceDates(LocalDate issueDate, LocalDate expiryDate, boolean requireUnexpired) {
        if (issueDate == null || expiryDate == null) {
            throw new InvalidRequestException("Licence issue date and expiry date are required");
        }
        if (!expiryDate.isAfter(issueDate)) {
            throw new InvalidRequestException("Licence expiry date must be after issue date");
        }
        if (requireUnexpired && isLicenceExpired(expiryDate)) {
            throw new InvalidRequestException("Licence is already expired");
        }
    }

    private boolean isLicenceExpired(LocalDate expiryDate) {
        return expiryDate.isBefore(LocalDate.now(ZoneOffset.UTC));
    }

    private String generateDriverCode() {
        for (int i = 0; i < MAX_CODE_ATTEMPTS; i++) {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
            String candidate = CODE_PREFIX + suffix;
            if (!driverRepository.existsByDriverCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique driver code");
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
