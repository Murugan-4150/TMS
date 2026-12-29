package com.tms.owner.mapper;

import com.tms.owner.dto.OwnerRequestDTO;
import com.tms.owner.dto.OwnerResponseDTO;
import com.tms.owner.entity.Owner;
import com.tms.owner.enums.OwnerStatus;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class OwnerMapper {

    public Owner toEntity(OwnerRequestDTO requestDTO, String ownerCode) {
        return Owner.builder()
                .ownerCode(ownerCode)
                .ownerName(trim(requestDTO.getOwnerName()))
                .email(normalizeEmail(requestDTO.getEmail()))
                .phone(trim(requestDTO.getPhone()))
                .address(trim(requestDTO.getAddress()))
                .city(trim(requestDTO.getCity()))
                .state(trim(requestDTO.getState()))
                .pincode(trim(requestDTO.getPincode()))
                .status(OwnerStatus.ACTIVE)
                .build();
    }

    public void updateEntityFromDTO(OwnerRequestDTO requestDTO, Owner owner) {
        owner.setOwnerName(trim(requestDTO.getOwnerName()));
        owner.setEmail(normalizeEmail(requestDTO.getEmail()));
        owner.setPhone(trim(requestDTO.getPhone()));
        owner.setAddress(trim(requestDTO.getAddress()));
        owner.setCity(trim(requestDTO.getCity()));
        owner.setState(trim(requestDTO.getState()));
        owner.setPincode(trim(requestDTO.getPincode()));
    }

    public OwnerResponseDTO toResponseDTO(Owner owner) {
        return OwnerResponseDTO.builder()
                .id(owner.getId())
                .ownerCode(owner.getOwnerCode())
                .ownerName(owner.getOwnerName())
                .email(owner.getEmail())
                .phone(owner.getPhone())
                .address(owner.getAddress())
                .city(owner.getCity())
                .state(owner.getState())
                .pincode(owner.getPincode())
                .status(owner.getStatus())
                .createdAt(owner.getCreatedAt())
                .updatedAt(owner.getUpdatedAt())
                .build();
    }

    public String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public String trim(String value) {
        return value == null ? null : value.trim();
    }
}
