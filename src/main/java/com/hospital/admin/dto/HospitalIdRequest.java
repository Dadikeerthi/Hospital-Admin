package com.hospital.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Generic request DTO carrying a hospital ID for POST endpoints.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalIdRequest {

    @NotNull(message = "Hospital ID is required")
    private Long hospitalId;
}
