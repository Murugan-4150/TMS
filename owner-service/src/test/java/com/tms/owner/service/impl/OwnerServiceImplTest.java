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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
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
class OwnerServiceImplTest {

    @Mock
    private OwnerRepository ownerRepository;

    private OwnerServiceImpl ownerService;

    @BeforeEach
    void setUp() {
        ownerService = new OwnerServiceImpl(ownerRepository, new OwnerMapper());
    }

    @Test
    void createOwner_validRequest_savesActiveOwnerWithGeneratedCode() {
        OwnerRequestDTO request = buildRequest("  Ops@RajeshTransport.com ", " +919876543210 ");

        when(ownerRepository.existsByEmailIgnoreCase("ops@rajeshtransport.com")).thenReturn(false);
        when(ownerRepository.existsByPhone("+919876543210")).thenReturn(false);
        when(ownerRepository.existsByOwnerCode(anyString())).thenReturn(false);
        when(ownerRepository.save(any(Owner.class))).thenAnswer(invocation -> {
            Owner saved = invocation.getArgument(0);
            saved.setId(1L);
            saved.setCreatedAt(LocalDateTime.of(2026, 12, 19, 6, 30));
            saved.setUpdatedAt(LocalDateTime.of(2026, 12, 19, 6, 30));
            return saved;
        });

        OwnerResponseDTO response = ownerService.createOwner(request);

        ArgumentCaptor<Owner> captor = ArgumentCaptor.forClass(Owner.class);
        verify(ownerRepository).save(captor.capture());

        assertThat(captor.getValue().getEmail()).isEqualTo("ops@rajeshtransport.com");
        assertThat(captor.getValue().getPhone()).isEqualTo("+919876543210");
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getOwnerCode()).matches("^OWN-[A-F0-9]{8}$");
        assertThat(response.getStatus()).isEqualTo(OwnerStatus.ACTIVE);
    }

    @Test
    void createOwner_duplicateEmail_throwsDuplicateResourceException() {
        OwnerRequestDTO request = buildRequest("ops@rajeshtransport.com", "+919876543210");
        when(ownerRepository.existsByEmailIgnoreCase("ops@rajeshtransport.com")).thenReturn(true);

        assertThatThrownBy(() -> ownerService.createOwner(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("email");

        verify(ownerRepository, never()).save(any(Owner.class));
    }

    @Test
    void createOwner_duplicatePhone_throwsDuplicateResourceException() {
        OwnerRequestDTO request = buildRequest("ops@rajeshtransport.com", "+919876543210");
        when(ownerRepository.existsByEmailIgnoreCase("ops@rajeshtransport.com")).thenReturn(false);
        when(ownerRepository.existsByPhone("+919876543210")).thenReturn(true);

        assertThatThrownBy(() -> ownerService.createOwner(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("phone");

        verify(ownerRepository, never()).save(any(Owner.class));
    }

    @Test
    void createOwner_blankOwnerName_throwsInvalidRequestException() {
        OwnerRequestDTO request = buildRequest("ops@rajeshtransport.com", "+919876543210");
        request.setOwnerName("   ");

        assertThatThrownBy(() -> ownerService.createOwner(request))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("name");

        verify(ownerRepository, never()).save(any(Owner.class));
    }

    @Test
    void getOwnerById_existingId_returnsOwnerResponse() {
        Owner owner = buildOwner(10L, OwnerStatus.ACTIVE);
        when(ownerRepository.findById(10L)).thenReturn(Optional.of(owner));

        OwnerResponseDTO response = ownerService.getOwnerById(10L);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getOwnerCode()).isEqualTo("OWN-1234ABCD");
    }

    @Test
    void getOwnerById_missingId_throwsResourceNotFoundException() {
        when(ownerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ownerService.getOwnerById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getAllOwners_validPagination_returnsPageOfOwners() {
        Owner owner = buildOwner(1L, OwnerStatus.ACTIVE);
        when(ownerRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(owner)));

        Page<OwnerResponseDTO> page = ownerService.getAllOwners(0, 10, "createdAt", "desc");

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getId()).isEqualTo(1L);
    }

    @Test
    void getAllOwners_invalidSortField_throwsInvalidRequestException() {
        assertThatThrownBy(() -> ownerService.getAllOwners(0, 10, "nonExistent", "asc"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("sortBy");
    }

    @Test
    void updateOwner_validRequest_updatesOwnerFields() {
        Owner existing = buildOwner(5L, OwnerStatus.ACTIVE);
        OwnerRequestDTO request = buildRequest("updated@rajeshtransport.com", "+919999988888");
        request.setOwnerName("Updated Transport Co");

        when(ownerRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(ownerRepository.existsByEmailIgnoreCaseAndIdNot("updated@rajeshtransport.com", 5L)).thenReturn(false);
        when(ownerRepository.existsByPhoneAndIdNot("+919999988888", 5L)).thenReturn(false);
        when(ownerRepository.save(any(Owner.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OwnerResponseDTO response = ownerService.updateOwner(5L, request);

        assertThat(response.getOwnerName()).isEqualTo("Updated Transport Co");
        assertThat(response.getEmail()).isEqualTo("updated@rajeshtransport.com");
        assertThat(response.getPhone()).isEqualTo("+919999988888");
    }

    @Test
    void updateOwner_duplicateEmailOnAnotherOwner_throwsDuplicateResourceException() {
        Owner existing = buildOwner(5L, OwnerStatus.ACTIVE);
        OwnerRequestDTO request = buildRequest("taken@rajeshtransport.com", "+919876543210");

        when(ownerRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(ownerRepository.existsByEmailIgnoreCaseAndIdNot("taken@rajeshtransport.com", 5L)).thenReturn(true);

        assertThatThrownBy(() -> ownerService.updateOwner(5L, request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("email");

        verify(ownerRepository, never()).save(any(Owner.class));
    }

    @Test
    void updateOwner_missingOwner_throwsResourceNotFoundException() {
        OwnerRequestDTO request = buildRequest("ops@rajeshtransport.com", "+919876543210");
        when(ownerRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ownerService.updateOwner(404L, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateOwnerStatus_activeToInactive_succeeds() {
        Owner existing = buildOwner(2L, OwnerStatus.ACTIVE);
        when(ownerRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(ownerRepository.save(any(Owner.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OwnerResponseDTO response = ownerService.updateOwnerStatus(
                2L,
                OwnerStatusUpdateDTO.builder().status(OwnerStatus.INACTIVE).build()
        );

        assertThat(response.getStatus()).isEqualTo(OwnerStatus.INACTIVE);
    }

    @Test
    void updateOwnerStatus_inactiveToActive_succeeds() {
        Owner existing = buildOwner(2L, OwnerStatus.INACTIVE);
        when(ownerRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(ownerRepository.save(any(Owner.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OwnerResponseDTO response = ownerService.updateOwnerStatus(
                2L,
                OwnerStatusUpdateDTO.builder().status(OwnerStatus.ACTIVE).build()
        );

        assertThat(response.getStatus()).isEqualTo(OwnerStatus.ACTIVE);
    }

    @Test
    void updateOwnerStatus_alreadyInactive_throwsInvalidRequestException() {
        Owner existing = buildOwner(2L, OwnerStatus.INACTIVE);
        when(ownerRepository.findById(2L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> ownerService.updateOwnerStatus(
                2L,
                OwnerStatusUpdateDTO.builder().status(OwnerStatus.INACTIVE).build()
        ))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("INACTIVE");

        verify(ownerRepository, never()).save(any(Owner.class));
    }

    @Test
    void searchOwners_escapesWildcardsAndReturnsMatches() {
        Owner owner = buildOwner(3L, OwnerStatus.ACTIVE);
        when(ownerRepository.searchOwners(eq("50\\%\\_fleet"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(owner)));

        Page<OwnerResponseDTO> page = ownerService.searchOwners("50%_fleet", 0, 10, "ownerName", "asc");

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void searchOwners_blankKeyword_throwsInvalidRequestException() {
        assertThatThrownBy(() -> ownerService.searchOwners("   ", 0, 10, "ownerName", "asc"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("keyword");
    }

    private OwnerRequestDTO buildRequest(String email, String phone) {
        return OwnerRequestDTO.builder()
                .ownerName("Rajesh Transport")
                .email(email)
                .phone(phone)
                .address("Plot 42, Industrial Area")
                .city("Bengaluru")
                .state("Karnataka")
                .pincode("560058")
                .build();
    }

    private Owner buildOwner(Long id, OwnerStatus status) {
        return Owner.builder()
                .id(id)
                .ownerCode("OWN-1234ABCD")
                .ownerName("Rajesh Transport")
                .email("ops@rajeshtransport.com")
                .phone("+919876543210")
                .address("Plot 42, Industrial Area")
                .city("Bengaluru")
                .state("Karnataka")
                .pincode("560058")
                .status(status)
                .createdAt(LocalDateTime.of(2026, 12, 19, 6, 30))
                .updatedAt(LocalDateTime.of(2026, 12, 19, 6, 30))
                .build();
    }
}
