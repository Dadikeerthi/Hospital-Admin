package com.hospital.admin.service.impl;

import com.hospital.admin.dto.*;
import com.hospital.admin.entity.*;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.enums.HospitalAccessRestriction;
import com.hospital.admin.exception.DuplicateResourceException;
import com.hospital.admin.exception.LicenseExpiredException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.*;
import com.hospital.admin.service.HospitalAdminDashboardService;
import com.hospital.admin.service.HospitalAdminAccessService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Implementation of {@link HospitalAdminDashboardService}.
 */
@Service
@RequiredArgsConstructor
public class HospitalAdminDashboardServiceImpl implements HospitalAdminDashboardService {

    private final HospitalRepository hospitalRepository;
    private final HospitalAddressRepository addressRepository;
    private final HospitalContactRepository contactRepository;
    private final HospitalLicenseRepository licenseRepository;
    private final DoctorHospitalRepository doctorHospitalRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final HospitalAdminAccessService hospitalAdminAccessService;
    private final AuditLogRepository auditLogRepository;

    @Override
    public HospitalSummaryResponse getHospitalSummary(Long hospitalId) {
        verifyHospitalOwnership(hospitalId);

        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found: " + hospitalId));

        HospitalAddress address = addressRepository.findByHospitalId(hospitalId).orElse(null);
        HospitalContact contact = contactRepository.findByHospitalId(hospitalId).orElse(null);
        HospitalLicense license = licenseRepository.findByHospitalIdAndIsCurrentTrue(hospitalId).orElse(null);

        return buildSummary(hospital, address, contact, license);
    }

    @Override
    @Transactional
    public HospitalSummaryResponse renewLicense(Long hospitalId, LicenseRenewalRequest request,
                                                 String documentPath) {
        verifyHospitalOwnership(hospitalId);

        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found: " + hospitalId));

        if (request.getValidTo() == null || !request.getValidTo().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("New license expiry date must be in the future");
        }
        if (request.getValidFrom() != null && request.getValidTo().isBefore(request.getValidFrom())) {
            throw new IllegalArgumentException("validTo must be after validFrom");
        }
        if (request.getNewLicenseNumber() != null
                && licenseRepository.existsByLicenseNumber(request.getNewLicenseNumber())) {
            throw new DuplicateResourceException("License number already exists");
        }

        licenseRepository.findByHospitalIdAndIsCurrentTrue(hospitalId)
                .ifPresent(old -> {
                    old.setIsCurrent(false);
                    licenseRepository.save(old);
                });

        HospitalLicense newLicense = HospitalLicense.builder()
                .hospital(hospital)
                .licenseNumber(request.getNewLicenseNumber() != null ? request.getNewLicenseNumber() : "RENEWED-" + hospitalId)
                .isCurrent(true)
                .validFrom(request.getValidFrom() != null ? request.getValidFrom() : LocalDate.now())
                .validTo(request.getValidTo())
                .documentPath(documentPath)
                .build();
        licenseRepository.save(newLicense);

        if (hospital.getAccessRestriction() == HospitalAccessRestriction.LICENSE_EXPIRED) {
            hospital.setAccessRestriction(HospitalAccessRestriction.NONE);
            hospitalRepository.save(hospital);
        }

        auditLogRepository.save(AuditLog.builder()
                .entity("HOSPITAL_LICENSE")
                .entityId(newLicense.getId())
                .action("LICENSE_RENEWED")
                .performedAt(LocalDateTime.now())
                .details("License renewed for hospitalId=" + hospitalId + ", validTo=" + request.getValidTo())
                .build());

        HospitalAddress address = addressRepository.findByHospitalId(hospitalId).orElse(null);
        HospitalContact contact = contactRepository.findByHospitalId(hospitalId).orElse(null);
        return buildSummary(hospital, address, contact, newLicense);
    }

    @Override
    @Transactional
    public DoctorHospitalResponse addOrLinkDoctor(Long hospitalId, AddDoctorRequest request) {
        verifyHospitalOwnership(hospitalId);

        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found: " + hospitalId));

        HospitalLicense license = licenseRepository.findByHospitalIdAndIsCurrentTrue(hospitalId)
                .orElseThrow(() -> new LicenseExpiredException("Hospital license has expired. Please renew your license to continue."));
        if (license.getValidTo().isBefore(LocalDate.now())) {
            throw new LicenseExpiredException("Hospital license has expired. Please renew your license to continue.");
        }

        String registrationId = normalizeRegistrationId(request.getRegistrationId());
        DoctorProfile profile = doctorProfileRepository.findByRegistrationId(registrationId).orElse(null);
        if (profile == null) {
            if (request.getDoctorId() != null) {
                throw new ResourceNotFoundException("No doctor found with the supplied registration ID");
            }
            profile = doctorProfileRepository.save(createPendingDoctorProfile(request, registrationId));
        } else if (request.getDoctorId() != null
                && !request.getDoctorId().equals(profile.getExternalDoctorId())) {
            throw new DuplicateResourceException("Doctor ID does not match the registration ID record");
        }

        if (profile.getApprovalStatus() == DoctorApprovalStatus.REJECTED) {
            throw new DuplicateResourceException("Doctor registration was rejected and cannot be linked");
        }
        if (profile.getApprovalStatus() == DoctorApprovalStatus.APPROVED
                && profile.getExternalDoctorId() == null) {
            throw new IllegalStateException("Approved doctor record has no external doctor ID");
        }
        if (doctorHospitalRepository.existsByHospitalIdAndDoctorProfile_Id(hospitalId, profile.getId())) {
            throw new DuplicateResourceException("Doctor is already linked to this hospital");
        }

        DoctorHospitalAssociationStatus status = profile.getApprovalStatus() == DoctorApprovalStatus.APPROVED
                ? DoctorHospitalAssociationStatus.LINKED
                : DoctorHospitalAssociationStatus.PENDING;
        DoctorHospital saved = doctorHospitalRepository.save(DoctorHospital.builder()
                .hospital(hospital)
                .doctorProfile(profile)
                .doctorId(profile.getExternalDoctorId())
                .associationStatus(status)
                .linkedAt(LocalDateTime.now())
                .build());

        return toResponse(saved);
    }

    @Override
    @Transactional
    public DoctorRegistrationLookupResponse findDoctorByRegistrationId(Long hospitalId, String registrationId) {
        verifyHospitalOwnership(hospitalId);
        hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found: " + hospitalId));
        String normalized = normalizeRegistrationId(registrationId);
        DoctorProfile profile = doctorProfileRepository.findByRegistrationId(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with the supplied registration ID"));
        return toProfileResponse(profile);
    }

    @Override
    @Transactional
    public List<DoctorHospitalResponse> getDoctors(Long hospitalId) {
        verifyHospitalOwnership(hospitalId);

        hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found: " + hospitalId));

        return doctorHospitalRepository.findByHospitalId(hospitalId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DoctorHospitalResponse updateDoctorProfile(Long associationId, UpdateDoctorProfileRequest request) {
        Long hospitalId = request.getHospitalId();
        verifyHospitalOwnership(hospitalId);

        DoctorHospital association = doctorHospitalRepository
                .findByIdAndHospitalId(associationId, hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor is not linked to this hospital"));
        if (association.getDoctorProfile() == null) {
            throw new ResourceNotFoundException("Doctor profile not found for this hospital association");
        }
        DoctorProfile profile = doctorProfileRepository.findByIdForUpdate(association.getDoctorProfile().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        profile.setDoctorName(request.getDoctorName().trim());
        profile.setSpecialisation(request.getSpecialisation().trim());
        profile.setPhone(request.getPhone().trim());
        profile.setEmail(request.getEmail().trim());
        doctorProfileRepository.save(profile);

        return toResponse(association);
    }

    /**
     * Requires the authenticated Keycloak subject to map to a Hospital Admin
     * employee and the matching hospital-admin association.
     */
    private void verifyHospitalOwnership(Long requestedHospitalId) {
        hospitalAdminAccessService.verifyHospitalOwnership(requestedHospitalId);
    }

    private DoctorProfile createPendingDoctorProfile(AddDoctorRequest request, String registrationId) {
        if (isBlank(request.getDoctorName()) || isBlank(request.getSpecialisation())
                || isBlank(request.getPhone()) || isBlank(request.getEmail())) {
            throw new IllegalArgumentException(
                    "Doctor name, specialisation, phone and email are required for a new registration");
        }
        return DoctorProfile.builder()
                .registrationId(registrationId)
                .doctorName(request.getDoctorName().trim())
                .specialisation(request.getSpecialisation().trim())
                .phone(request.getPhone().trim())
                .email(request.getEmail().trim())
                .approvalStatus(DoctorApprovalStatus.PENDING)
                .build();
    }

    private String normalizeRegistrationId(String registrationId) {
        if (isBlank(registrationId)) {
            throw new IllegalArgumentException("Doctor registration ID is required");
        }
        return registrationId.trim().toUpperCase(Locale.ROOT);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private HospitalSummaryResponse buildSummary(Hospital hospital,
                                                   HospitalAddress address,
                                                   HospitalContact contact,
                                                   HospitalLicense license) {
        String licenseStatus = "UNKNOWN";
        LocalDate validTo = null;
        String licenseNumber = null;
        LocalDate validFrom = null;

        if (license != null) {
            validTo = license.getValidTo();
            validFrom = license.getValidFrom();
            licenseNumber = license.getLicenseNumber();
            LocalDate now = LocalDate.now();
            if (validTo.isBefore(now)) {
                licenseStatus = "EXPIRED";
            } else if (!validTo.isAfter(now.plusDays(30))) {
                licenseStatus = "EXPIRING_SOON";
            } else {
                licenseStatus = "OK";
            }
        }

        return HospitalSummaryResponse.builder()
                .hospitalId(hospital.getId())
                .name(hospital.getName())
                .registrationNumber(hospital.getRegistrationNumber())
                .hospitalType(hospital.getType() != null ? hospital.getType().getName() : null)
                .operationalStatus(hospital.getOperationalStatus().name())
                .accessRestriction(hospital.getAccessRestriction().name())
                .yearOfEstablishment(hospital.getYearOfEstablishment())
                .primaryPhone(contact != null ? contact.getPrimaryPhone() : null)
                .email(contact != null ? contact.getEmail() : null)
                .website(contact != null ? contact.getWebsite() : null)
                .city(address != null ? address.getCity() : null)
                .state(address != null ? address.getState() : null)
                .country(address != null ? address.getCountry() : null)
                .licenseNumber(licenseNumber)
                .licenseValidFrom(validFrom)
                .licenseValidTo(validTo)
                .licenseStatus(licenseStatus)
                .build();
    }

    private DoctorHospitalResponse toResponse(DoctorHospital dh) {
        DoctorProfile profile = dh.getDoctorProfile();
        return DoctorHospitalResponse.builder()
                .associationId(dh.getId())
                .doctorId(dh.getDoctorId())
                .associationStatus(dh.getAssociationStatus().name())
                .linkedAt(dh.getLinkedAt())
                .requiresApproval(dh.getAssociationStatus() == DoctorHospitalAssociationStatus.PENDING ? "YES" : "NO")
                .registrationId(profile != null ? profile.getRegistrationId() : null)
                .doctorName(profile != null ? profile.getDoctorName() : null)
                .specialisation(profile != null ? profile.getSpecialisation() : null)
                .phone(profile != null ? profile.getPhone() : null)
                .email(profile != null ? profile.getEmail() : null)
                .build();
    }

    private DoctorRegistrationLookupResponse toProfileResponse(DoctorProfile profile) {
        return DoctorRegistrationLookupResponse.builder()
                .doctorId(profile.getExternalDoctorId())
                .registrationId(profile.getRegistrationId())
                .doctorName(profile.getDoctorName())
                .specialisation(profile.getSpecialisation())
                .approvalStatus(profile.getApprovalStatus().name())
                .build();
    }
}
