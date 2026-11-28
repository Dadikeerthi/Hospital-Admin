package com.hospital.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request to add or link a doctor to a hospital.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddDoctorRequest {
    @NotNull(message = "Hospital ID is required")
    private Long hospitalId;

    /** External doctor ID from the Doctor microservice. Null for a brand-new doctor. */
    private Long doctorId;

    // Fields required only when registering a brand-new doctor
    private String doctorName;
    private String registrationId;
    private String specialisation;
    private String phone;
    private String email;
}
