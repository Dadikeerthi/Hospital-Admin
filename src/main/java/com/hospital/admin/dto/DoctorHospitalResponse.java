package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Doctor entry in the hospital doctor list.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoctorHospitalResponse {
    private Long associationId;
    private Long doctorId;
    private String associationStatus;   // PENDING, LINKED, REJECTED
    private LocalDateTime linkedAt;
    private String requiresApproval;    // YES / NO
    private String registrationId;
    private String doctorName;
    private String specialisation;
    private String phone;
    private String email;
}
