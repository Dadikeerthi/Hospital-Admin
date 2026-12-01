package com.hospital.admin.controller;

import com.hospital.admin.dto.ApproveDoctorRequest;
import com.hospital.admin.dto.DoctorApprovalResponse;
import com.hospital.admin.dto.RejectDoctorRequest;
import com.hospital.admin.service.PlatformAdminDoctorApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/platform-admin/doctors")
public class PlatformAdminDoctorApprovalController {

    private final PlatformAdminDoctorApprovalService approvalService;

    @PostMapping("/pending/list")
    public ResponseEntity<List<DoctorApprovalResponse>> getPendingApprovals() {
        return ResponseEntity.ok(approvalService.getPendingDoctorApprovals());
    }

    @PostMapping("/{doctorProfileId}/approve")
    public ResponseEntity<DoctorApprovalResponse> approveDoctor(
            @PathVariable Long doctorProfileId,
            @RequestBody @Valid ApproveDoctorRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(approvalService.approveDoctor(
                doctorProfileId, request.getExternalDoctorId(), jwt.getSubject()));
    }

    @PostMapping("/{doctorProfileId}/reject")
    public ResponseEntity<DoctorApprovalResponse> rejectDoctor(
            @PathVariable Long doctorProfileId,
            @RequestBody @Valid RejectDoctorRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(approvalService.rejectDoctor(
                doctorProfileId, request.getReason(), jwt.getSubject()));
    }
}