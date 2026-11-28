package com.hospital.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;

/**
 * Request DTO for hospital license information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalLicenseRequest {

    @NotBlank(message = "License number is required")
    @Size(max = 50, message = "License number must be at most 50 characters")
    private String licenseNumber;

    @NotNull(message = "License valid from date is required")
    private LocalDate validFrom;

    @NotNull(message = "License valid to date is required")
    private LocalDate validTo;

    // No validation on file here – the document will be sent as a multipart file separately.
}
