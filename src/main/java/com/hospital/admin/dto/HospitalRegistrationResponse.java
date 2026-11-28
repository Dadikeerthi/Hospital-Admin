package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for a successful hospital registration.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalRegistrationResponse {

    private Long hospitalId;
    private String hospitalName;
    private String registrationNumber;
    private String operationalStatus;
    private String registrationMessage;
}
