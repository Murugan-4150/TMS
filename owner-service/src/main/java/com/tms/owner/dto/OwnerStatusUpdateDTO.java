package com.tms.owner.dto;

import com.tms.owner.enums.OwnerStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnerStatusUpdateDTO {

    @NotNull(message = "Status is required")
    private OwnerStatus status;
}
