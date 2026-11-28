package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Hospital dashboard summary returned by GET /hospitals/{id}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalSummaryResponse {
    private Long hospitalId;
    private String name;
    private String registrationNumber;
    private String hospitalType;
    private String operationalStatus;
    private String accessRestriction;
    private Integer yearOfEstablishment;

    // Contact
    private String primaryPhone;
    private String email;
    private String website;

    // Address
    private String city;
    private String state;
    private String country;

    // License
    private String licenseNumber;
    private LocalDate licenseValidFrom;
    private LocalDate licenseValidTo;
    private String licenseStatus;   // OK, EXPIRING_SOON, EXPIRED
}
