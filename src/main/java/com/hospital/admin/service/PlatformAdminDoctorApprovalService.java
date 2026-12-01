package com.hospital.admin.service;

import com.hospital.admin.dto.DoctorApprovalResponse;

import java.util.List;

public interface PlatformAdminDoctorApprovalService {
    List<DoctorApprovalResponse> getPendingDoctorApprovals();
    DoctorApprovalResponse approveDoctor(Long doctorProfileId, Long externalDoctorId, String reviewerSubject);
    DoctorApprovalResponse rejectDoctor(Long doctorProfileId, String reason, String reviewerSubject);
}