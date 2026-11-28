package com.hospital.admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for hospital contact information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalContactRequest {

    @NotBlank(message = "Primary phone is required")
    @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Primary phone must be a valid phone number")
    private String primaryPhone;

    @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Secondary phone must be a valid phone number")
    private String secondaryPhone;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    private String email;

    @Size(max = 200, message = "Website URL must be at most 200 characters")
    private String website;

    @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Emergency contact must be a valid phone number")
    private String emergencyContact;
}
