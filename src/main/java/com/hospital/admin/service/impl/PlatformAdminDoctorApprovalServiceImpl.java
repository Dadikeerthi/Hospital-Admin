package com.hospital.admin.service.impl;

import com.hospital.admin.dto.DoctorApprovalResponse;
import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.exception.DuplicateResourceException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.DoctorHospitalRepository;
import com.hospital.admin.repository.DoctorProfileRepository;
import com.hospital.admin.service.PlatformAdminDoctorApprovalService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PlatformAdminDoctorApprovalServiceImpl implements PlatformAdminDoctorApprovalService {

    private final DoctorProfileRepository doctorProfileRepository;
    private final DoctorHospitalRepository doctorHospitalRepository;

    @Override
    @Transactional(readOnly = true)
    public List<DoctorApprovalResponse> getPendingDoctorApprovals() {
        return doctorProfileRepository.findByApprovalStatusOrderByCreatedAtAsc(DoctorApprovalStatus.PENDING)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public DoctorApprovalResponse approveDoctor(Long doctorProfileId, Long externalDoctorId, String reviewerSubject) {
        validateReviewer(reviewerSubject);
        if (externalDoctorId == null || externalDoctorId <= 0) {
            throw new IllegalArgumentException("External doctor ID must be positive");
        }
        DoctorProfile profile = findPendingProfile(doctorProfileId);
        if (doctorProfileRepository.existsByExternalDoctorId(externalDoctorId)) {
            throw new DuplicateResourceException("External doctor ID is already assigned to another profile");
        }

        profile.setExternalDoctorId(externalDoctorId);
        profile.setApprovalStatus(DoctorApprovalStatus.APPROVED);
        profile.setReviewedAt(LocalDateTime.now());
        profile.setReviewedBy(reviewerSubject);
        profile.setRejectionReason(null);
        doctorProfileRepository.save(profile);

        List<DoctorHospital> pendingAssociations = doctorHospitalRepository
                .findByDoctorProfile_IdAndAssociationStatus(profile.getId(), DoctorHospitalAssociationStatus.PENDING);
        pendingAssociations.forEach(association -> {
            association.setDoctorId(externalDoctorId);
            association.setAssociationStatus(DoctorHospitalAssociationStatus.LINKED);
            association.setLinkedAt(profile.getReviewedAt());
        });
        doctorHospitalRepository.saveAll(pendingAssociations);

        return toResponse(profile);
    }

    @Override
    @Transactional
    public DoctorApprovalResponse rejectDoctor(Long doctorProfileId, String reason, String reviewerSubject) {
        validateReviewer(reviewerSubject);
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("A rejection reason of at most 500 characters is required");
        }
        DoctorProfile profile = findPendingProfile(doctorProfileId);

        profile.setApprovalStatus(DoctorApprovalStatus.REJECTED);
        profile.setReviewedAt(LocalDateTime.now());
        profile.setReviewedBy(reviewerSubject);
        profile.setRejectionReason(reason.trim());
        doctorProfileRepository.save(profile);

        List<DoctorHospital> pendingAssociations = doctorHospitalRepository
                .findByDoctorProfile_IdAndAssociationStatus(profile.getId(), DoctorHospitalAssociationStatus.PENDING);
        pendingAssociations.forEach(association ->
                association.setAssociationStatus(DoctorHospitalAssociationStatus.REJECTED));
        doctorHospitalRepository.saveAll(pendingAssociations);

        return toResponse(profile);
    }

    private DoctorProfile findPendingProfile(Long doctorProfileId) {
        DoctorProfile profile = doctorProfileRepository.findByIdForUpdate(doctorProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        if (profile.getApprovalStatus() != DoctorApprovalStatus.PENDING) {
            throw new DuplicateResourceException("Doctor profile is no longer pending review");
        }
        return profile;
    }

    private void validateReviewer(String reviewerSubject) {
        if (reviewerSubject == null || reviewerSubject.isBlank()) {
            throw new AccessDeniedException("Platform Admin identity is required");
        }
    }

    private DoctorApprovalResponse toResponse(DoctorProfile profile) {
        List<Long> hospitalIds = doctorHospitalRepository.findByDoctorProfile_Id(profile.getId())
                .stream()
                .map(DoctorHospital::getHospital)
                .map(hospital -> hospital.getId())
                .distinct()
                .toList();
        return DoctorApprovalResponse.builder()
                .doctorProfileId(profile.getId())
                .registrationId(profile.getRegistrationId())
                .doctorName(profile.getDoctorName())
                .specialisation(profile.getSpecialisation())
                .phone(profile.getPhone())
                .email(profile.getEmail())
                .externalDoctorId(profile.getExternalDoctorId())
                .approvalStatus(profile.getApprovalStatus().name())
                .hospitalIds(hospitalIds)
                .submittedAt(profile.getCreatedAt())
                .reviewedAt(profile.getReviewedAt())
                .reviewedBy(profile.getReviewedBy())
                .rejectionReason(profile.getRejectionReason())
                .build();
    }
}