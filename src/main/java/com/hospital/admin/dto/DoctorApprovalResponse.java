package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoctorApprovalResponse {
    private Long doctorProfileId;
    private String registrationId;
    private String doctorName;
    private String specialisation;
    private String phone;
    private String email;
    private Long externalDoctorId;
    private String approvalStatus;
    private List<Long> hospitalIds;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private String reviewedBy;
    private String rejectionReason;
}