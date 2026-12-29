package com.tms.owner.service.impl;

import com.tms.owner.dto.OwnerRequestDTO;
import com.tms.owner.dto.OwnerResponseDTO;
import com.tms.owner.dto.OwnerStatusUpdateDTO;
import com.tms.owner.entity.Owner;
import com.tms.owner.enums.OwnerStatus;
import com.tms.owner.exception.DuplicateResourceException;
import com.tms.owner.exception.InvalidRequestException;
import com.tms.owner.exception.ResourceNotFoundException;
import com.tms.owner.mapper.OwnerMapper;
import com.tms.owner.repository.OwnerRepository;
import com.tms.owner.service.OwnerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OwnerServiceImpl implements OwnerService {

    private static final String OWNER_CODE_PREFIX = "OWN-";
    private static final int MAX_OWNER_CODE_ATTEMPTS = 5;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "ownerCode",
            "ownerName",
            "city",
            "state",
            "status",
            "createdAt",
            "updatedAt"
    );

    private final OwnerRepository ownerRepository;
    private final OwnerMapper ownerMapper;

    @Override
    @Transactional
    public OwnerResponseDTO createOwner(OwnerRequestDTO requestDTO) {
        validateOwnerName(requestDTO);

        String normalizedEmail = ownerMapper.normalizeEmail(requestDTO.getEmail());
        String normalizedPhone = ownerMapper.trim(requestDTO.getPhone());

        if (ownerRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An owner with this email address already exists");
        }
        if (ownerRepository.existsByPhone(normalizedPhone)) {
            throw new DuplicateResourceException("An owner with this phone number already exists");
        }

        String ownerCode = generateUniqueOwnerCode();
        Owner owner = ownerMapper.toEntity(requestDTO, ownerCode);
        Owner savedOwner = ownerRepository.save(owner);

        log.info("Registered new owner with id={} and ownerCode={}", savedOwner.getId(), savedOwner.getOwnerCode());
        return ownerMapper.toResponseDTO(savedOwner);
    }

    @Override
    @Transactional(readOnly = true)
    public OwnerResponseDTO getOwnerById(Long id) {
        Owner owner = findOwnerOrThrow(id);
        log.debug("Retrieved owner details for id={} and ownerCode={}", owner.getId(), owner.getOwnerCode());
        return ownerMapper.toResponseDTO(owner);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OwnerResponseDTO> getAllOwners(int page, int size, String sortBy, String sortDir) {
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        Page<OwnerResponseDTO> result = ownerRepository.findAll(pageable)
                .map(ownerMapper::toResponseDTO);
        log.debug("Listed owners page={} size={} totalElements={}", page, size, result.getTotalElements());
        return result;
    }

    @Override
    @Transactional
    public OwnerResponseDTO updateOwner(Long id, OwnerRequestDTO requestDTO) {
        validateOwnerName(requestDTO);
        Owner existingOwner = findOwnerOrThrow(id);

        String normalizedEmail = ownerMapper.normalizeEmail(requestDTO.getEmail());
        String normalizedPhone = ownerMapper.trim(requestDTO.getPhone());

        if (ownerRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, id)) {
            throw new DuplicateResourceException("Another owner with this email address already exists");
        }
        if (ownerRepository.existsByPhoneAndIdNot(normalizedPhone, id)) {
            throw new DuplicateResourceException("Another owner with this phone number already exists");
        }

        ownerMapper.updateEntityFromDTO(requestDTO, existingOwner);
        Owner updatedOwner = ownerRepository.save(existingOwner);

        log.info("Updated owner with id={} and ownerCode={}", updatedOwner.getId(), updatedOwner.getOwnerCode());
        return ownerMapper.toResponseDTO(updatedOwner);
    }

    @Override
    @Transactional
    public OwnerResponseDTO updateOwnerStatus(Long id, OwnerStatusUpdateDTO statusUpdateDTO) {
        if (statusUpdateDTO == null || statusUpdateDTO.getStatus() == null) {
            throw new InvalidRequestException("Owner status must not be null");
        }

        Owner owner = findOwnerOrThrow(id);
        OwnerStatus currentStatus = owner.getStatus();
        OwnerStatus targetStatus = statusUpdateDTO.getStatus();

        if (currentStatus == targetStatus) {
            throw new InvalidRequestException(
                    "Owner with id " + id + " is already " + targetStatus.name()
            );
        }

        owner.setStatus(targetStatus);
        Owner updatedOwner = ownerRepository.save(owner);

        log.info("Changed status for owner id={} from {} to {}",
                updatedOwner.getId(), currentStatus, targetStatus);
        return ownerMapper.toResponseDTO(updatedOwner);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OwnerResponseDTO> searchOwners(
            String keyword,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new InvalidRequestException("Search keyword must not be blank");
        }

        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        String escapedKeyword = escapeLikeWildcards(keyword.trim());

        Page<OwnerResponseDTO> result = ownerRepository.searchOwners(escapedKeyword, pageable)
                .map(ownerMapper::toResponseDTO);
        log.debug("Searched owners page={} size={} matchedElements={}",
                page, size, result.getTotalElements());
        return result;
    }

    private Owner findOwnerOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException("Owner id must be a positive number");
        }
        return ownerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found with id: " + id));
    }

    private void validateOwnerName(OwnerRequestDTO requestDTO) {
        if (requestDTO == null || requestDTO.getOwnerName() == null || requestDTO.getOwnerName().trim().isEmpty()) {
            throw new InvalidRequestException("Owner name must not be empty");
        }
    }

    private String generateUniqueOwnerCode() {
        for (int attempt = 0; attempt < MAX_OWNER_CODE_ATTEMPTS; attempt++) {
            String randomPart = UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 8)
                    .toUpperCase(Locale.ROOT);
            String candidate = OWNER_CODE_PREFIX + randomPart;
            if (!ownerRepository.existsByOwnerCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique owner code after "
                + MAX_OWNER_CODE_ATTEMPTS + " attempts");
    }

    private Pageable buildPageable(int page, int size, String sortBy, String sortDir) {
        if (page < 0) {
            throw new InvalidRequestException("Page index must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (sortBy == null || !ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new InvalidRequestException(
                    "Invalid sortBy field '" + sortBy + "'. Allowed fields: " + ALLOWED_SORT_FIELDS
            );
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

    private String escapeLikeWildcards(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
