package com.tms.owner.service;

import com.tms.owner.dto.OwnerRequestDTO;
import com.tms.owner.dto.OwnerResponseDTO;
import com.tms.owner.dto.OwnerStatusUpdateDTO;
import org.springframework.data.domain.Page;

public interface OwnerService {

    OwnerResponseDTO createOwner(OwnerRequestDTO requestDTO);

    OwnerResponseDTO getOwnerById(Long id);

    Page<OwnerResponseDTO> getAllOwners(int page, int size, String sortBy, String sortDir);

    OwnerResponseDTO updateOwner(Long id, OwnerRequestDTO requestDTO);

    OwnerResponseDTO updateOwnerStatus(Long id, OwnerStatusUpdateDTO statusUpdateDTO);

    Page<OwnerResponseDTO> searchOwners(String keyword, int page, int size, String sortBy, String sortDir);
}
