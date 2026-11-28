package com.hospital.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * License renewal request submitted by the hospital admin.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LicenseRenewalRequest {
    @NotNull(message = "Hospital ID is required")
    private Long hospitalId;
    private String newLicenseNumber;
    private LocalDate validFrom;
    @NotNull(message = "Valid-to expiry date is required")
    private LocalDate validTo;
}
