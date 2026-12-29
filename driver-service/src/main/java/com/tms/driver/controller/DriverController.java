package com.tms.driver.controller;

import com.tms.driver.dto.DriverAvailabilityUpdateDTO;
import com.tms.driver.dto.DriverEligibilityDTO;
import com.tms.driver.dto.DriverRequestDTO;
import com.tms.driver.dto.DriverResponseDTO;
import com.tms.driver.enums.DriverAvailability;
import com.tms.driver.service.DriverService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/drivers")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;

    @PostMapping
    public ResponseEntity<DriverResponseDTO> createDriver(@Valid @RequestBody DriverRequestDTO request) {
        DriverResponseDTO created = driverService.createDriver(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DriverResponseDTO> getDriverById(@PathVariable Long id) {
        return ResponseEntity.ok(driverService.getDriverById(id));
    }

    @GetMapping
    public ResponseEntity<Page<DriverResponseDTO>> getDrivers(
            @RequestParam(required = false) DriverAvailability availability,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return ResponseEntity.ok(driverService.getDrivers(availability, page, size, sortBy, sortDir));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DriverResponseDTO> updateDriver(
            @PathVariable Long id,
            @Valid @RequestBody DriverRequestDTO request
    ) {
        return ResponseEntity.ok(driverService.updateDriver(id, request));
    }

    @PatchMapping("/{id}/availability")
    public ResponseEntity<DriverResponseDTO> updateAvailability(
            @PathVariable Long id,
            @Valid @RequestBody DriverAvailabilityUpdateDTO request
    ) {
        return ResponseEntity.ok(driverService.updateAvailability(id, request));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<DriverResponseDTO>> searchDrivers(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "driverName") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir
    ) {
        return ResponseEntity.ok(driverService.searchDrivers(keyword, page, size, sortBy, sortDir));
    }

    @GetMapping("/{id}/eligibility")
    public ResponseEntity<DriverEligibilityDTO> checkEligibility(@PathVariable Long id) {
        return ResponseEntity.ok(driverService.checkEligibility(id));
    }
}
