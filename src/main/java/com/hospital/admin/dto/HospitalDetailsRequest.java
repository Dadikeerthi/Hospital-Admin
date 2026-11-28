package com.hospital.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for the core hospital details.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalDetailsRequest {

    @NotBlank(message = "Hospital name is required")
    private String name;

    @NotBlank(message = "Registration number is required")
    @Size(max = 50, message = "Registration number must be at most 50 characters")
    private String registrationNumber;

    @NotNull(message = "Hospital type ID is required")
    private Long typeId;

    @NotNull(message = "Year of establishment is required")
    private Integer yearOfEstablishment;
}
