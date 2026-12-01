package com.hospital.admin.service.impl;

import com.hospital.admin.dto.DoctorApprovalResponse;
import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.exception.DuplicateResourceException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.DoctorHospitalRepository;
import com.hospital.admin.repository.DoctorProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlatformAdminDoctorApprovalServiceImplTest {

    private static final Long PROFILE_ID = 17L;
    private static final Long HOSPITAL_ID = 5L;
    private static final String REVIEWER_SUBJECT = "platform-admin-subject";

    @Mock
    private DoctorProfileRepository doctorProfileRepository;
    @Mock
    private DoctorHospitalRepository doctorHospitalRepository;

    @InjectMocks
    private PlatformAdminDoctorApprovalServiceImpl approvalService;

    @Test
    void returnsPendingProfilesWithRequestingHospitalIds() {
        DoctorProfile profile = pendingProfile();
        when(doctorProfileRepository.findByApprovalStatusOrderByCreatedAtAsc(DoctorApprovalStatus.PENDING))
                .thenReturn(List.of(profile));
        when(doctorHospitalRepository.findByDoctorProfile_Id(PROFILE_ID))
                .thenReturn(List.of(association(profile, DoctorHospitalAssociationStatus.PENDING)));

        List<DoctorApprovalResponse> response = approvalService.getPendingDoctorApprovals();

        assertEquals(1, response.size());
        assertEquals(PROFILE_ID, response.get(0).getDoctorProfileId());
        assertEquals(List.of(HOSPITAL_ID), response.get(0).getHospitalIds());
        assertEquals("PENDING", response.get(0).getApprovalStatus());
    }

    @Test
    void approvalLinksEveryPendingHospitalRequestAndStoresReviewer() {
        DoctorProfile profile = pendingProfile();
        DoctorHospital first = association(profile, DoctorHospitalAssociationStatus.PENDING);
        DoctorHospital second = association(profile, DoctorHospitalAssociationStatus.PENDING);
        second.setHospital(Hospital.builder().id(6L).build());
        when(doctorProfileRepository.findByIdForUpdate(PROFILE_ID)).thenReturn(Optional.of(profile));
        when(doctorProfileRepository.existsByExternalDoctorId(42L)).thenReturn(false);
        when(doctorProfileRepository.save(any(DoctorProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(doctorHospitalRepository.findByDoctorProfile_IdAndAssociationStatus(
                PROFILE_ID, DoctorHospitalAssociationStatus.PENDING)).thenReturn(List.of(first, second));
        when(doctorHospitalRepository.findByDoctorProfile_Id(PROFILE_ID)).thenReturn(List.of(first, second));

        DoctorApprovalResponse response = approvalService.approveDoctor(PROFILE_ID, 42L, REVIEWER_SUBJECT);

        assertEquals(DoctorApprovalStatus.APPROVED, profile.getApprovalStatus());
        assertEquals(42L, profile.getExternalDoctorId());
        assertEquals(REVIEWER_SUBJECT, profile.getReviewedBy());
        assertEquals("APPROVED", response.getApprovalStatus());
        assertEquals(42L, response.getExternalDoctorId());
        assertEquals(List.of(HOSPITAL_ID, 6L), response.getHospitalIds());
        for (DoctorHospital association : List.of(first, second)) {
            assertEquals(42L, association.getDoctorId());
            assertEquals(DoctorHospitalAssociationStatus.LINKED, association.getAssociationStatus());
            assertEquals(profile.getReviewedAt(), association.getLinkedAt());
        }
        verify(doctorHospitalRepository).saveAll(List.of(first, second));
    }

    @Test
    void rejectionMarksPendingRequestsAndRecordsReason() {
        DoctorProfile profile = pendingProfile();
        DoctorHospital association = association(profile, DoctorHospitalAssociationStatus.PENDING);
        when(doctorProfileRepository.findByIdForUpdate(PROFILE_ID)).thenReturn(Optional.of(profile));
        when(doctorProfileRepository.save(any(DoctorProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(doctorHospitalRepository.findByDoctorProfile_IdAndAssociationStatus(
                PROFILE_ID, DoctorHospitalAssociationStatus.PENDING)).thenReturn(List.of(association));
        when(doctorHospitalRepository.findByDoctorProfile_Id(PROFILE_ID)).thenReturn(List.of(association));

        DoctorApprovalResponse response = approvalService.rejectDoctor(PROFILE_ID, "Invalid registration", REVIEWER_SUBJECT);

        assertEquals(DoctorApprovalStatus.REJECTED, profile.getApprovalStatus());
        assertEquals("Invalid registration", profile.getRejectionReason());
        assertEquals(REVIEWER_SUBJECT, profile.getReviewedBy());
        assertEquals(DoctorHospitalAssociationStatus.REJECTED, association.getAssociationStatus());
        assertEquals("REJECTED", response.getApprovalStatus());
        assertEquals("Invalid registration", response.getRejectionReason());
        verify(doctorHospitalRepository).saveAll(List.of(association));
    }

    @Test
    void rejectsDuplicateExternalDoctorIdWithoutChangingProfile() {
        DoctorProfile profile = pendingProfile();
        when(doctorProfileRepository.findByIdForUpdate(PROFILE_ID)).thenReturn(Optional.of(profile));
        when(doctorProfileRepository.existsByExternalDoctorId(42L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> approvalService.approveDoctor(PROFILE_ID, 42L, REVIEWER_SUBJECT));

        assertEquals(DoctorApprovalStatus.PENDING, profile.getApprovalStatus());
        verify(doctorProfileRepository, never()).save(any(DoctorProfile.class));
    }

    @Test
    void refusesToReviewProfileThatIsNoLongerPending() {
        DoctorProfile profile = pendingProfile();
        profile.setApprovalStatus(DoctorApprovalStatus.APPROVED);
        when(doctorProfileRepository.findByIdForUpdate(PROFILE_ID)).thenReturn(Optional.of(profile));

        assertThrows(DuplicateResourceException.class,
                () -> approvalService.rejectDoctor(PROFILE_ID, "reason", REVIEWER_SUBJECT));

        verify(doctorHospitalRepository, never()).saveAll(any());
    }

    @Test
    void reportsMissingDoctorProfile() {
        when(doctorProfileRepository.findByIdForUpdate(PROFILE_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> approvalService.rejectDoctor(PROFILE_ID, "reason", REVIEWER_SUBJECT));
    }

    private DoctorProfile pendingProfile() {
        return DoctorProfile.builder()
                .id(PROFILE_ID)
                .registrationId("REG-2026-17")
                .doctorName("Pending Doctor")
                .specialisation("Cardiology")
                .phone("9000000000")
                .email("doctor@example.test")
                .approvalStatus(DoctorApprovalStatus.PENDING)
                .createdAt(LocalDateTime.now().minusDays(1))
                .build();
    }

    private DoctorHospital association(DoctorProfile profile, DoctorHospitalAssociationStatus status) {
        return DoctorHospital.builder()
                .hospital(Hospital.builder().id(HOSPITAL_ID).build())
                .doctorProfile(profile)
                .associationStatus(status)
                .build();
    }
}