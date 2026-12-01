package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoctorRegistrationLookupResponse {
    private Long doctorId;
    private String registrationId;
    private String doctorName;
    private String specialisation;
    private String approvalStatus;
}