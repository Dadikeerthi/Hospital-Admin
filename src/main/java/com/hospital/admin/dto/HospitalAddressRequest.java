package com.hospital.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for hospital address information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalAddressRequest {

    @NotBlank(message = "Address line 1 is required")
    private String line1;

    private String line2;

    private String landmark;

    @NotBlank(message = "City is required")
    private String city;

    @NotBlank(message = "District is required")
    private String district;

    @NotBlank(message = "State is required")
    private String state;

    @NotBlank(message = "Country is required")
    @Builder.Default
    private String country = "India";

    @NotBlank(message = "Postal code is required")
    @Size(max = 20, message = "Postal code must be at most 20 characters")
    private String postalCode;
}
