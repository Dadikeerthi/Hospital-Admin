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
 * Editable doctor details for a hospital association.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateDoctorProfileRequest {

    @NotNull(message = "Hospital ID is required")
    private Long hospitalId;

    @NotBlank(message = "Doctor name is required")
    @Size(max = 255, message = "Doctor name must not exceed 255 characters")
    private String doctorName;

    @NotBlank(message = "Specialisation is required")
    @Size(max = 150, message = "Specialisation must not exceed 150 characters")
    private String specialisation;

    @NotBlank(message = "Phone is required")
    @Size(max = 20, message = "Phone must not exceed 20 characters")
    private String phone;

    @NotBlank(message = "Email is required")
    @Email(message = "Doctor email must be valid")
    @Size(max = 255, message = "Doctor email must not exceed 255 characters")
    private String email;
}