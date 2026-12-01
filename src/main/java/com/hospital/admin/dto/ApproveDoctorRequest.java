package com.hospital.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveDoctorRequest {

    @NotNull(message = "External doctor ID is required")
    @Positive(message = "External doctor ID must be positive")
    private Long externalDoctorId;
}