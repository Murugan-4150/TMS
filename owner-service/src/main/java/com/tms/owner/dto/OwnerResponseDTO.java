package com.tms.owner.dto;

import com.tms.owner.enums.OwnerStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnerResponseDTO {

    private Long id;

    private String ownerCode;

    private String ownerName;

    private String email;

    private String phone;

    private String address;

    private String city;

    private String state;

    private String pincode;

    private OwnerStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
