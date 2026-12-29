package com.tms.owner.controller;

import com.tms.owner.dto.OwnerRequestDTO;
import com.tms.owner.dto.OwnerResponseDTO;
import com.tms.owner.dto.OwnerStatusUpdateDTO;
import com.tms.owner.service.OwnerService;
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
@RequestMapping("/api/v1/owners")
@RequiredArgsConstructor
public class OwnerController {

    private final OwnerService ownerService;

    @PostMapping
    public ResponseEntity<OwnerResponseDTO> createOwner(@Valid @RequestBody OwnerRequestDTO request) {
        OwnerResponseDTO created = ownerService.createOwner(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OwnerResponseDTO> getOwnerById(@PathVariable Long id) {
        return ResponseEntity.ok(ownerService.getOwnerById(id));
    }

    @GetMapping
    public ResponseEntity<Page<OwnerResponseDTO>> getAllOwners(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return ResponseEntity.ok(ownerService.getAllOwners(page, size, sortBy, sortDir));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OwnerResponseDTO> updateOwner(
            @PathVariable Long id,
            @Valid @RequestBody OwnerRequestDTO request
    ) {
        return ResponseEntity.ok(ownerService.updateOwner(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<OwnerResponseDTO> updateOwnerStatus(
            @PathVariable Long id,
            @Valid @RequestBody OwnerStatusUpdateDTO request
    ) {
        return ResponseEntity.ok(ownerService.updateOwnerStatus(id, request));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<OwnerResponseDTO>> searchOwners(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "ownerName") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir
    ) {
        return ResponseEntity.ok(ownerService.searchOwners(keyword, page, size, sortBy, sortDir));
    }
}
