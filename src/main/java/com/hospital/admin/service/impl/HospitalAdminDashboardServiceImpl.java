package com.hospital.admin.service.impl;

import com.hospital.admin.dto.*;
import com.hospital.admin.entity.*;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.enums.HospitalAccessRestriction;
import com.hospital.admin.exception.AuthenticationException;
import com.hospital.admin.exception.DuplicateResourceException;
import com.hospital.admin.exception.LicenseExpiredException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.*;
import com.hospital.admin.service.HospitalAdminDashboardService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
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
    private final EmployeeRepository employeeRepository;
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

        hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found: " + hospitalId));

        HospitalLicense license = licenseRepository.findByHospitalIdAndIsCurrentTrue(hospitalId)
                .orElseThrow(() -> new LicenseExpiredException("Hospital license has expired. Please renew your license to continue."));
        if (license.getValidTo().isBefore(LocalDate.now())) {
            throw new LicenseExpiredException("Hospital license has expired. Please renew your license to continue.");
        }

        if (request.getDoctorId() != null
                && doctorHospitalRepository.existsByDoctorIdAndHospitalId(request.getDoctorId(), hospitalId)) {
            throw new DuplicateResourceException("Doctor is already linked to this hospital");
        }

        DoctorHospitalAssociationStatus status = request.getDoctorId() != null
                ? DoctorHospitalAssociationStatus.LINKED
                : DoctorHospitalAssociationStatus.PENDING;

        Hospital hospital = hospitalRepository.getReferenceById(hospitalId);
        DoctorHospital mapping = DoctorHospital.builder()
                .hospital(hospital)
                .doctorId(request.getDoctorId() != null ? request.getDoctorId() : 0L)
                .associationStatus(status)
                .linkedAt(LocalDateTime.now())
                .build();
        DoctorHospital saved = doctorHospitalRepository.save(mapping);

        return toResponse(saved);
    }

    @Override
    public List<DoctorHospitalResponse> getDoctors(Long hospitalId) {
        verifyHospitalOwnership(hospitalId);

        hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found: " + hospitalId));

        return doctorHospitalRepository.findByHospitalId(hospitalId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /**
     * Ensures the authenticated Keycloak user (if linked to a hospital Employee)
     * can only access or modify their own hospital.
     */
    private void verifyHospitalOwnership(Long requestedHospitalId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return;
        }
        Optional<Employee> employeeOpt = Optional.empty();
        if (jwt.getSubject() != null) {
            employeeOpt = employeeRepository.findByKeycloakUserId(jwt.getSubject());
        }
        if (employeeOpt.isEmpty()) {
            String email = jwt.getClaimAsString("email");
            if (email == null) {
                email = jwt.getClaimAsString("preferred_username");
            }
            if (email != null) {
                employeeOpt = employeeRepository.findByEmail(email);
            }
        }
        if (employeeOpt.isPresent()) {
            Long userHospitalId = employeeOpt.get().getHospital().getId();
            if (!userHospitalId.equals(requestedHospitalId)) {
                throw new AuthenticationException("Access denied for hospital " + requestedHospitalId);
            }
        }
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
        return DoctorHospitalResponse.builder()
                .associationId(dh.getId())
                .doctorId(dh.getDoctorId())
                .associationStatus(dh.getAssociationStatus().name())
                .linkedAt(dh.getLinkedAt())
                .requiresApproval(dh.getAssociationStatus() == DoctorHospitalAssociationStatus.PENDING ? "YES" : "NO")
                .build();
    }
}
