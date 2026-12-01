package com.hospital.admin.service.impl;

import com.hospital.admin.dto.AddDoctorRequest;
import com.hospital.admin.dto.DoctorHospitalResponse;
import com.hospital.admin.dto.DoctorRegistrationLookupResponse;
import com.hospital.admin.dto.UpdateDoctorProfileRequest;
import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.HospitalLicense;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.exception.DuplicateResourceException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.AuditLogRepository;
import com.hospital.admin.repository.DoctorHospitalRepository;
import com.hospital.admin.repository.DoctorProfileRepository;
import com.hospital.admin.repository.HospitalAddressRepository;
import com.hospital.admin.repository.HospitalContactRepository;
import com.hospital.admin.repository.HospitalLicenseRepository;
import com.hospital.admin.repository.HospitalRepository;
import com.hospital.admin.service.HospitalAdminAccessService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HospitalAdminDashboardServiceImplTest {

    private static final Long HOSPITAL_ID = 5L;

    @Mock
    private HospitalRepository hospitalRepository;
    @Mock
    private HospitalAddressRepository addressRepository;
    @Mock
    private HospitalContactRepository contactRepository;
    @Mock
    private HospitalLicenseRepository licenseRepository;
    @Mock
    private DoctorHospitalRepository doctorHospitalRepository;
    @Mock
    private DoctorProfileRepository doctorProfileRepository;
    @Mock
    private HospitalAdminAccessService hospitalAdminAccessService;
    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private HospitalAdminDashboardServiceImpl dashboardService;


    @Test
    void createsRealPendingDoctorProfileWithoutPlaceholderId() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        stubHospitalAndValidLicense();
        when(doctorProfileRepository.findByRegistrationId("REG-2026-1")).thenReturn(Optional.empty());
        when(doctorProfileRepository.save(any(DoctorProfile.class))).thenAnswer(invocation -> {
            DoctorProfile profile = invocation.getArgument(0);
            profile.setId(88L);
            return profile;
        });
        when(doctorHospitalRepository.existsByHospitalIdAndDoctorProfile_Id(HOSPITAL_ID, 88L))
                .thenReturn(false);
        when(doctorHospitalRepository.save(any(DoctorHospital.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DoctorHospitalResponse response = dashboardService.addOrLinkDoctor(HOSPITAL_ID, newDoctorRequest());

        ArgumentCaptor<DoctorProfile> profileCaptor = ArgumentCaptor.forClass(DoctorProfile.class);
        verify(doctorProfileRepository).save(profileCaptor.capture());
        assertEquals("REG-2026-1", profileCaptor.getValue().getRegistrationId());
        assertEquals(DoctorApprovalStatus.PENDING, profileCaptor.getValue().getApprovalStatus());
        assertEquals("PENDING", response.getAssociationStatus());
        assertEquals("YES", response.getRequiresApproval());
        assertNull(response.getDoctorId());
        assertEquals("REG-2026-1", response.getRegistrationId());

        ArgumentCaptor<DoctorHospital> associationCaptor = ArgumentCaptor.forClass(DoctorHospital.class);
        verify(doctorHospitalRepository).save(associationCaptor.capture());
        assertNull(associationCaptor.getValue().getDoctorId());
        assertEquals(88L, associationCaptor.getValue().getDoctorProfile().getId());
    }

    @Test
    void linksExistingApprovedDoctorFoundByRegistrationIdWithoutCreatingDuplicateProfile() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        stubHospitalAndValidLicense();
        DoctorProfile existing = DoctorProfile.builder()
                .id(88L)
                .registrationId("REG-2026-1")
                .doctorName("Existing Doctor")
                .specialisation("Cardiology")
                .phone("9000000000")
                .email("doctor@example.test")
                .externalDoctorId(42L)
                .approvalStatus(DoctorApprovalStatus.APPROVED)
                .build();
        when(doctorProfileRepository.findByRegistrationId("REG-2026-1")).thenReturn(Optional.of(existing));
        when(doctorHospitalRepository.existsByHospitalIdAndDoctorProfile_Id(HOSPITAL_ID, 88L))
                .thenReturn(false);
        when(doctorHospitalRepository.save(any(DoctorHospital.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DoctorHospitalResponse response = dashboardService.addOrLinkDoctor(HOSPITAL_ID, newDoctorRequest());

        assertEquals(42L, response.getDoctorId());
        assertEquals("LINKED", response.getAssociationStatus());
        assertEquals("NO", response.getRequiresApproval());
        verify(doctorProfileRepository, never()).save(any(DoctorProfile.class));
    }

    @Test
    void reusesExistingPendingProfileForAnotherHospitalAssociation() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        stubHospitalAndValidLicense();
        DoctorProfile existing = DoctorProfile.builder()
                .id(88L)
                .registrationId("REG-2026-1")
                .doctorName("Pending Doctor")
                .specialisation("Cardiology")
                .phone("9000000000")
                .email("doctor@example.test")
                .approvalStatus(DoctorApprovalStatus.PENDING)
                .build();
        when(doctorProfileRepository.findByRegistrationId("REG-2026-1")).thenReturn(Optional.of(existing));
        when(doctorHospitalRepository.existsByHospitalIdAndDoctorProfile_Id(HOSPITAL_ID, 88L))
                .thenReturn(false);
        when(doctorHospitalRepository.save(any(DoctorHospital.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DoctorHospitalResponse response = dashboardService.addOrLinkDoctor(HOSPITAL_ID, newDoctorRequest());

        assertEquals("PENDING", response.getAssociationStatus());
        verify(doctorProfileRepository, never()).save(any(DoctorProfile.class));
    }

    @Test
    void looksUpDoctorUsingNormalizedRegistrationId() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        when(hospitalRepository.findById(HOSPITAL_ID)).thenReturn(Optional.of(Hospital.builder()
                .id(HOSPITAL_ID)
                .build()));
        DoctorProfile existing = DoctorProfile.builder()
                .registrationId("REG-2026-1")
                .doctorName("Existing Doctor")
                .specialisation("Cardiology")
                .externalDoctorId(42L)
                .approvalStatus(DoctorApprovalStatus.APPROVED)
                .build();
        when(doctorProfileRepository.findByRegistrationId("REG-2026-1")).thenReturn(Optional.of(existing));

        DoctorRegistrationLookupResponse response = dashboardService.findDoctorByRegistrationId(
                HOSPITAL_ID, " reg-2026-1 ");

        assertEquals("REG-2026-1", response.getRegistrationId());
        assertEquals(42L, response.getDoctorId());
        assertEquals("APPROVED", response.getApprovalStatus());
    }

    @Test
    void updatesOnlyEditableFieldsForDoctorLinkedToHospital() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        DoctorProfile profile = DoctorProfile.builder()
                .id(88L)
                .registrationId("REG-2026-1")
                .doctorName("Old Doctor")
                .specialisation("Cardiology")
                .phone("9000000000")
                .email("old@example.test")
                .externalDoctorId(42L)
                .approvalStatus(DoctorApprovalStatus.APPROVED)
                .build();
        DoctorHospital association = DoctorHospital.builder()
                .id(71L)
                .hospital(Hospital.builder().id(HOSPITAL_ID).build())
                .doctorId(42L)
                .doctorProfile(profile)
                .associationStatus(com.hospital.admin.enums.DoctorHospitalAssociationStatus.LINKED)
                .build();
        when(doctorHospitalRepository.findByIdAndHospitalId(71L, HOSPITAL_ID))
                .thenReturn(Optional.of(association));
        when(doctorProfileRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(profile));
        when(doctorProfileRepository.save(profile)).thenReturn(profile);

        DoctorHospitalResponse response = dashboardService.updateDoctorProfile(71L,
                UpdateDoctorProfileRequest.builder()
                        .hospitalId(HOSPITAL_ID)
                        .doctorName(" Updated Doctor ")
                        .specialisation(" Neurology ")
                        .phone(" 9111111111 ")
                        .email(" updated@example.test ")
                        .build());

        assertEquals("Updated Doctor", profile.getDoctorName());
        assertEquals("Neurology", profile.getSpecialisation());
        assertEquals("9111111111", profile.getPhone());
        assertEquals("updated@example.test", profile.getEmail());
        assertEquals("REG-2026-1", profile.getRegistrationId());
        assertEquals(42L, profile.getExternalDoctorId());
        assertEquals(DoctorApprovalStatus.APPROVED, profile.getApprovalStatus());
        assertEquals("LINKED", response.getAssociationStatus());
        assertEquals("REG-2026-1", response.getRegistrationId());
        verify(doctorProfileRepository).save(profile);
    }

    @Test
    void rejectsEditingDoctorNotLinkedToAdminHospital() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        when(doctorHospitalRepository.findByIdAndHospitalId(71L, HOSPITAL_ID))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> dashboardService.updateDoctorProfile(71L,
                updateDoctorRequest()));
        verify(doctorProfileRepository, never()).save(any(DoctorProfile.class));
    }

    @Test
    void returnsNotFoundForUnknownDoctorProfile() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        when(doctorHospitalRepository.findByIdAndHospitalId(404L, HOSPITAL_ID))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> dashboardService.updateDoctorProfile(404L,
                updateDoctorRequest()));
        verify(doctorProfileRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void rejectsDuplicateAssociationForSameHospital() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        stubHospitalAndValidLicense();
        DoctorProfile existing = DoctorProfile.builder()
                .id(88L)
                .registrationId("REG-2026-1")
                .approvalStatus(DoctorApprovalStatus.PENDING)
                .build();
        when(doctorProfileRepository.findByRegistrationId("REG-2026-1")).thenReturn(Optional.of(existing));
        when(doctorHospitalRepository.existsByHospitalIdAndDoctorProfile_Id(HOSPITAL_ID, 88L))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> dashboardService.addOrLinkDoctor(HOSPITAL_ID, newDoctorRequest()));
        verify(doctorHospitalRepository, never()).save(any(DoctorHospital.class));
    }

    @Test
    void deniesAccessWhenRequestedHospitalDoesNotMatchAdminMapping() {
        doThrow(new AccessDeniedException("Access denied"))
                .when(hospitalAdminAccessService).verifyHospitalOwnership(6L);

        assertThrows(AccessDeniedException.class, () -> dashboardService.getDoctors(6L));
        verify(hospitalRepository, never()).findById(6L);
    }

    @Test
    void delegatesHospitalOwnershipCheckToSharedAccessService() {
        authorizeForHospital(HOSPITAL_ID, "HOSPITAL_ADMIN");
        when(hospitalRepository.findById(HOSPITAL_ID))
                .thenReturn(Optional.of(Hospital.builder().id(HOSPITAL_ID).build()));
        when(doctorHospitalRepository.findByHospitalId(HOSPITAL_ID)).thenReturn(List.of());

        dashboardService.getDoctors(HOSPITAL_ID);

        verify(hospitalAdminAccessService).verifyHospitalOwnership(HOSPITAL_ID);
    }

    private void stubHospitalAndValidLicense() {
        Hospital hospital = Hospital.builder().id(HOSPITAL_ID).build();
        when(hospitalRepository.findById(HOSPITAL_ID)).thenReturn(Optional.of(hospital));
        when(licenseRepository.findByHospitalIdAndIsCurrentTrue(HOSPITAL_ID))
                .thenReturn(Optional.of(HospitalLicense.builder()
                        .validTo(LocalDate.now().plusDays(30))
                        .build()));
    }

    private AddDoctorRequest newDoctorRequest() {
        return AddDoctorRequest.builder()
                .hospitalId(HOSPITAL_ID)
                .registrationId(" reg-2026-1 ")
                .doctorName("New Doctor")
                .specialisation("Cardiology")
                .phone("9000000000")
                .email("doctor@example.test")
                .build();
    }

    private UpdateDoctorProfileRequest updateDoctorRequest() {
        return UpdateDoctorProfileRequest.builder()
                .hospitalId(HOSPITAL_ID)
                .doctorName("Updated Doctor")
                .specialisation("Neurology")
                .phone("9111111111")
                .email("updated@example.test")
                .build();
    }

    private void authorizeForHospital(Long hospitalId, String role) {
        doNothing().when(hospitalAdminAccessService).verifyHospitalOwnership(hospitalId);
    }
}