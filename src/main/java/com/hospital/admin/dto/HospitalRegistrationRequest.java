package com.hospital.admin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Wrapper request DTO that aggregates all registration related sub-requests.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalRegistrationRequest {

    @NotNull(message = "Hospital details are required")
    @Valid
    private HospitalDetailsRequest hospitalDetails;

    @NotNull(message = "Hospital address is required")
    @Valid
    private HospitalAddressRequest address;

    @NotNull(message = "Hospital contact is required")
    @Valid
    private HospitalContactRequest contact;

    @NotNull(message = "Hospital license is required")
    @Valid
    private HospitalLicenseRequest license;

    // Optional statutory information – validated only if present
    @Valid
    private HospitalStatutoryRequest statutory;

    @NotNull(message = "Hospital admin (first employee) is required")
    @Valid
    private HospitalAdminRequest admin;

    @NotNull(message = "Terms acceptance is required")
    @AssertTrue(message = "You must accept the terms and conditions")
    private Boolean termsAccepted;
}
