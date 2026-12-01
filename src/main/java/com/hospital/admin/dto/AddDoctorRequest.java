package com.hospital.admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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

    /** External doctor ID, accepted only when it matches the local registration-ID profile. */
    private Long doctorId;

    @NotBlank(message = "Doctor registration ID is required")
    @Size(max = 100, message = "Doctor registration ID must not exceed 100 characters")
    private String registrationId;

    // Required when the registration ID is not yet in the local doctor directory
    @Size(max = 255, message = "Doctor name must not exceed 255 characters")
    private String doctorName;
    @Size(max = 150, message = "Specialisation must not exceed 150 characters")
    private String specialisation;
    @Size(max = 20, message = "Phone must not exceed 20 characters")
    private String phone;
    @Email(message = "Doctor email must be valid")
    @Size(max = 255, message = "Doctor email must not exceed 255 characters")
    private String email;
}
