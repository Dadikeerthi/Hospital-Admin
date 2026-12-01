package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlockDateDoctorOptionResponse {
    private Long associationId;
    private Long doctorProfileId;
    private String registrationId;
    private String doctorName;
    private String specialisation;
}