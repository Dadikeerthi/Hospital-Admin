package com.hospital.admin.service;

import com.hospital.admin.dto.BlockDateDoctorOptionResponse;
import com.hospital.admin.dto.HospitalDoctorBlockedDateRequest;
import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.HospitalDoctorBlockedDate;
import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.exception.DuplicateResourceException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.DoctorHospitalRepository;
import com.hospital.admin.repository.HospitalDoctorBlockedDateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HospitalBlockDateServiceTest {

    @Mock
    private HospitalAdminAccessService accessService;
    @Mock
    private DoctorHospitalRepository doctorHospitalRepository;
    @Mock
    private HospitalDoctorBlockedDateRepository blockedDateRepository;

    @InjectMocks
    private HospitalBlockDateService service;

    @Test
    void listsOnlyEligibleDoctorsForAuthenticatedAdminsHospital() {
        DoctorProfile profile = DoctorProfile.builder()
                .id(19L)
                .registrationId("REG-19")
                .doctorName("Approved Doctor")
                .specialisation("Cardiology")
                .approvalStatus(DoctorApprovalStatus.APPROVED)
                .externalDoctorId(190L)
                .build();
        DoctorHospital association = DoctorHospital.builder()
                .id(12L)
                .doctorId(190L)
                .doctorProfile(profile)
                .associationStatus(DoctorHospitalAssociationStatus.LINKED)
                .build();
        when(accessService.requireCurrentHospitalId()).thenReturn(5L);
        when(doctorHospitalRepository.findEligibleDoctorsForBlockDates(
                5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED))
                .thenReturn(List.of(association));

        List<BlockDateDoctorOptionResponse> response = service.listEligibleDoctors();

        assertEquals(1, response.size());
        assertEquals(12L, response.get(0).getAssociationId());
        assertEquals(19L, response.get(0).getDoctorProfileId());
        assertEquals("REG-19", response.get(0).getRegistrationId());
        assertEquals("Approved Doctor", response.get(0).getDoctorName());
        assertEquals("Cardiology", response.get(0).getSpecialisation());
        verify(doctorHospitalRepository).findEligibleDoctorsForBlockDates(
                5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED);
    }

    @Test
    void doesNotQueryDoctorsWhenHospitalAdminIdentityIsNotMapped() {
        when(accessService.requireCurrentHospitalId()).thenThrow(new AccessDeniedException("Access denied"));

        assertThrows(AccessDeniedException.class, () -> service.listEligibleDoctors());

        verify(doctorHospitalRepository, never()).findEligibleDoctorsForBlockDates(
                5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED);
    }

    @Test
    void addsSingleDateForEligibleHospitalDoctorAndNormalizesText() {
        DoctorHospital association = eligibleAssociation();
        LocalDate startDate = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
        when(accessService.requireCurrentHospitalId()).thenReturn(5L);
        when(doctorHospitalRepository.findEligibleDoctorForBlockDateUpdate(
                12L, 5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED))
                .thenReturn(Optional.of(association));
        when(blockedDateRepository.existsByDoctorHospital_IdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                12L, startDate, startDate)).thenReturn(false);
        when(blockedDateRepository.save(any(HospitalDoctorBlockedDate.class))).thenAnswer(invocation -> {
            HospitalDoctorBlockedDate saved = invocation.getArgument(0);
            saved.setId(31L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });
        HospitalDoctorBlockedDateRequest request = request(
                HospitalDoctorBlockedDateRequest.Type.SINGLE, startDate, null);
        request.setReason("  conference  ");
        request.setNote("  away  ");

        var response = service.addBlockedDate(12L, request);

        assertEquals(31L, response.getId());
        assertEquals(startDate, response.getStartDate());
        assertEquals(startDate, response.getEndDate());
        assertEquals("conference", response.getReason());
        assertEquals("away", response.getNote());
        assertEquals("Approved Doctor", response.getDoctorName());
    }

    @Test
    void rejectsOverlappingBlockDates() {
        DoctorHospital association = eligibleAssociation();
        LocalDate startDate = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
        when(accessService.requireCurrentHospitalId()).thenReturn(5L);
        when(doctorHospitalRepository.findEligibleDoctorForBlockDateUpdate(
                12L, 5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED))
                .thenReturn(Optional.of(association));
        when(blockedDateRepository.existsByDoctorHospital_IdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                12L, startDate.plusDays(2), startDate)).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.addBlockedDate(12L, request(
                        HospitalDoctorBlockedDateRequest.Type.RANGE, startDate, startDate.plusDays(2))));

        verify(blockedDateRepository, never()).save(any(HospitalDoctorBlockedDate.class));
    }

    @Test
    void rejectsMissingOrReversedDateRange() {
        DoctorHospital association = eligibleAssociation();
        LocalDate startDate = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
        when(accessService.requireCurrentHospitalId()).thenReturn(5L);
        when(doctorHospitalRepository.findEligibleDoctorForBlockDateUpdate(
                12L, 5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED))
                .thenReturn(Optional.of(association));

        assertThrows(IllegalArgumentException.class,
                () -> service.addBlockedDate(12L, request(
                        HospitalDoctorBlockedDateRequest.Type.RANGE, startDate, null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.addBlockedDate(12L, request(
                        HospitalDoctorBlockedDateRequest.Type.RANGE, startDate, startDate.minusDays(1))));

        verify(blockedDateRepository, never()).save(any(HospitalDoctorBlockedDate.class));
    }

    @Test
    void rejectsPastDatesBeforeCheckingForConflicts() {
        when(accessService.requireCurrentHospitalId()).thenReturn(5L);
        when(doctorHospitalRepository.findEligibleDoctorForBlockDateUpdate(
                12L, 5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED))
                .thenReturn(Optional.of(eligibleAssociation()));

        assertThrows(IllegalArgumentException.class,
                () -> service.addBlockedDate(12L, request(
                        HospitalDoctorBlockedDateRequest.Type.SINGLE,
                        LocalDate.now(ZoneId.of("Asia/Kolkata")).minusDays(1), null)));

        verify(blockedDateRepository, never())
                .existsByDoctorHospital_IdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        12L, LocalDate.now(ZoneId.of("Asia/Kolkata")),
                        LocalDate.now(ZoneId.of("Asia/Kolkata")));
    }

    @Test
    void removesOnlyBlockDateBelongingToSelectedAssociation() {
        DoctorHospital association = eligibleAssociation();
        HospitalDoctorBlockedDate blockedDate = HospitalDoctorBlockedDate.builder()
                .id(31L)
                .doctorHospital(association)
                .startDate(LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1))
                .endDate(LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1))
                .reason("conference")
                .build();
        when(accessService.requireCurrentHospitalId()).thenReturn(5L);
        when(doctorHospitalRepository.findEligibleDoctorForBlockDateUpdate(
                12L, 5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED))
                .thenReturn(Optional.of(association));
        when(blockedDateRepository.findByIdAndDoctorHospital_Id(31L, 12L))
                .thenReturn(Optional.of(blockedDate));

        service.removeBlockedDate(12L, 31L);

        verify(blockedDateRepository).delete(blockedDate);
    }

    @Test
    void listRequiresAnEligibleAssociationInAuthenticatedHospital() {
        when(accessService.requireCurrentHospitalId()).thenReturn(5L);
        when(doctorHospitalRepository.findEligibleDoctorForBlockDate(
                12L, 5L, DoctorHospitalAssociationStatus.LINKED, DoctorApprovalStatus.APPROVED))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.listBlockedDates(12L));

        verify(blockedDateRepository, never()).findByDoctorHospital_IdOrderByStartDateAsc(12L);
    }

    private DoctorHospital eligibleAssociation() {
        DoctorProfile profile = DoctorProfile.builder()
                .id(19L)
                .registrationId("REG-19")
                .doctorName("Approved Doctor")
                .specialisation("Cardiology")
                .approvalStatus(DoctorApprovalStatus.APPROVED)
                .externalDoctorId(190L)
                .build();
        return DoctorHospital.builder()
                .id(12L)
                .doctorId(190L)
                .doctorProfile(profile)
                .associationStatus(DoctorHospitalAssociationStatus.LINKED)
                .build();
    }

    private HospitalDoctorBlockedDateRequest request(
            HospitalDoctorBlockedDateRequest.Type type, LocalDate startDate, LocalDate endDate) {
        return HospitalDoctorBlockedDateRequest.builder()
                .type(type)
                .startDate(startDate)
                .endDate(endDate)
                .reason("conference")
                .build();
    }
}