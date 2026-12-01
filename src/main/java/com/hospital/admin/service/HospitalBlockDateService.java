package com.hospital.admin.service;

import com.hospital.admin.dto.BlockDateDoctorOptionResponse;
import com.hospital.admin.dto.HospitalDoctorBlockedDateRequest;
import com.hospital.admin.dto.HospitalDoctorBlockedDateResponse;
import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.HospitalDoctorBlockedDate;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.exception.DuplicateResourceException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.DoctorHospitalRepository;
import com.hospital.admin.repository.HospitalDoctorBlockedDateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HospitalBlockDateService {

    private static final ZoneId HOSPITAL_TIME_ZONE = ZoneId.of("Asia/Kolkata");
    private static final String ASSOCIATION_NOT_FOUND = "Eligible doctor association not found for this hospital";

    private final HospitalAdminAccessService accessService;
    private final DoctorHospitalRepository doctorHospitalRepository;
    private final HospitalDoctorBlockedDateRepository blockedDateRepository;

    @Transactional(readOnly = true)
    public List<BlockDateDoctorOptionResponse> listEligibleDoctors() {
        Long hospitalId = accessService.requireCurrentHospitalId();
        return doctorHospitalRepository.findEligibleDoctorsForBlockDates(
                        hospitalId,
                        DoctorHospitalAssociationStatus.LINKED,
                        DoctorApprovalStatus.APPROVED)
                .stream()
                .map(association -> BlockDateDoctorOptionResponse.builder()
                        .associationId(association.getId())
                        .doctorProfileId(association.getDoctorProfile().getId())
                        .registrationId(association.getDoctorProfile().getRegistrationId())
                        .doctorName(association.getDoctorProfile().getDoctorName())
                        .specialisation(association.getDoctorProfile().getSpecialisation())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<HospitalDoctorBlockedDateResponse> listBlockedDates(Long associationId) {
        Long hospitalId = accessService.requireCurrentHospitalId();
        DoctorHospital association = findEligibleAssociation(associationId, hospitalId);
        return blockedDateRepository.findByDoctorHospital_IdOrderByStartDateAsc(association.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public HospitalDoctorBlockedDateResponse addBlockedDate(
            Long associationId, HospitalDoctorBlockedDateRequest request) {
        Long hospitalId = accessService.requireCurrentHospitalId();
        DoctorHospital association = lockEligibleAssociation(associationId, hospitalId);
        LocalDate startDate = request.getStartDate();
        LocalDate endDate = resolveEndDate(request, startDate);

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date must be on or after the start date");
        }
        if (startDate.isBefore(LocalDate.now(HOSPITAL_TIME_ZONE))) {
            throw new IllegalArgumentException("Block date cannot be in the past");
        }
        if (blockedDateRepository.existsByDoctorHospital_IdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                association.getId(), endDate, startDate)) {
            throw new DuplicateResourceException("Block date overlaps an existing block for this doctor");
        }

        HospitalDoctorBlockedDate blockedDate = blockedDateRepository.save(HospitalDoctorBlockedDate.builder()
                .doctorHospital(association)
                .startDate(startDate)
                .endDate(endDate)
                .reason(request.getReason().trim())
                .note(normalize(request.getNote()))
                .build());
        return toResponse(blockedDate);
    }

    @Transactional
    public void removeBlockedDate(Long associationId, Long blockDateId) {
        Long hospitalId = accessService.requireCurrentHospitalId();
        DoctorHospital association = lockEligibleAssociation(associationId, hospitalId);
        HospitalDoctorBlockedDate blockedDate = blockedDateRepository
                .findByIdAndDoctorHospital_Id(blockDateId, association.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Block date not found for this doctor and hospital"));
        blockedDateRepository.delete(blockedDate);
    }

    private LocalDate resolveEndDate(HospitalDoctorBlockedDateRequest request, LocalDate startDate) {
        if (request.getType() == HospitalDoctorBlockedDateRequest.Type.SINGLE) {
            return startDate;
        }
        if (request.getType() == HospitalDoctorBlockedDateRequest.Type.RANGE && request.getEndDate() != null) {
            return request.getEndDate();
        }
        throw new IllegalArgumentException("End date is required for a date range");
    }

    private DoctorHospital findEligibleAssociation(Long associationId, Long hospitalId) {
        return doctorHospitalRepository.findEligibleDoctorForBlockDate(
                        associationId,
                        hospitalId,
                        DoctorHospitalAssociationStatus.LINKED,
                        DoctorApprovalStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException(ASSOCIATION_NOT_FOUND));
    }

    private DoctorHospital lockEligibleAssociation(Long associationId, Long hospitalId) {
        return doctorHospitalRepository.findEligibleDoctorForBlockDateUpdate(
                        associationId,
                        hospitalId,
                        DoctorHospitalAssociationStatus.LINKED,
                        DoctorApprovalStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException(ASSOCIATION_NOT_FOUND));
    }

    private HospitalDoctorBlockedDateResponse toResponse(HospitalDoctorBlockedDate blockedDate) {
        DoctorHospital association = blockedDate.getDoctorHospital();
        var profile = association.getDoctorProfile();
        return HospitalDoctorBlockedDateResponse.builder()
                .id(blockedDate.getId())
                .associationId(association.getId())
                .doctorProfileId(profile.getId())
                .doctorName(profile.getDoctorName())
                .startDate(blockedDate.getStartDate())
                .endDate(blockedDate.getEndDate())
                .reason(blockedDate.getReason())
                .note(blockedDate.getNote())
                .createdAt(blockedDate.getCreatedAt())
                .build();
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}