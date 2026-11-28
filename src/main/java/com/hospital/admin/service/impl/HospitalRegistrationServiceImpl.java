package com.hospital.admin.service.impl;

import com.hospital.admin.dto.*;
import com.hospital.admin.entity.*;
import com.hospital.admin.enums.HospitalAccessRestriction;
import com.hospital.admin.enums.HospitalOperationalStatus;
import com.hospital.admin.repository.*;
import com.hospital.admin.service.HospitalRegistrationService;
import com.hospital.admin.service.KeycloakClientService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Service implementation for registering a new Hospital together with its first Hospital Admin.
 * Provisions the Hospital Admin user in Keycloak and persists all hospital records transactionally.
 */
@Service
@RequiredArgsConstructor
public class HospitalRegistrationServiceImpl implements HospitalRegistrationService {

    private final HospitalRepository hospitalRepository;
    private final HospitalTypeRepository hospitalTypeRepository;
    private final HospitalAddressRepository addressRepository;
    private final HospitalContactRepository contactRepository;
    private final HospitalStatutoryRepository statutoryRepository;
    private final HospitalLicenseRepository licenseRepository;
    private final EmployeeRepository employeeRepository;
    private final HospitalAdminRepository adminRepository;
    private final AuditLogRepository auditLogRepository;
    private final KeycloakClientService keycloakClientService;

    @Override
    @Transactional
    public HospitalRegistrationResponse register(HospitalRegistrationRequest request,
                                                 String licenseDocumentPath) {

        // ----------- 1. Validate Hospital Type & Passwords ----------
        Long typeId = request.getHospitalDetails().getTypeId();
        if (!hospitalTypeRepository.existsById(typeId)) {
            throw new IllegalArgumentException("Hospital type with id " + typeId + " does not exist");
        }

        HospitalAdminRequest admin = request.getAdmin();
        if (!admin.getPassword().equals(admin.getConfirmPassword())) {
            throw new IllegalArgumentException("Password and confirm password do not match");
        }

        // ----------- 2. Uniqueness checks ----------
        HospitalDetailsRequest details = request.getHospitalDetails();

        if (hospitalRepository.existsByRegistrationNumber(details.getRegistrationNumber())) {
            throw new IllegalArgumentException("Hospital registration number already exists");
        }

        HospitalContactRequest contact = request.getContact();
        if (contactRepository.existsByPrimaryPhone(contact.getPrimaryPhone())) {
            throw new IllegalArgumentException("Hospital primary phone already exists");
        }
        if (contactRepository.existsByEmail(contact.getEmail())) {
            throw new IllegalArgumentException("Hospital email already exists");
        }

        if (employeeRepository.existsByEmployeeCode(admin.getEmployeeCode())) {
            throw new IllegalArgumentException("Employee code already exists");
        }
        if (employeeRepository.existsByPhone(admin.getPhone())) {
            throw new IllegalArgumentException("Employee phone already exists");
        }
        if (employeeRepository.existsByEmail(admin.getEmail())) {
            throw new IllegalArgumentException("Employee email already exists");
        }

        HospitalLicenseRequest license = request.getLicense();
        if (licenseRepository.existsByLicenseNumber(license.getLicenseNumber())) {
            throw new IllegalArgumentException("License number already exists");
        }
        if (!license.getValidTo().isAfter(license.getValidFrom())) {
            throw new IllegalArgumentException("License validTo must be after validFrom");
        }

        // ----------- 3. Provision Hospital Admin in Keycloak ----------
        String keycloakUserId = keycloakClientService.createHospitalAdminUser(
                admin.getEmail(),
                admin.getName(),
                admin.getPassword(),
                "HOSPITAL_ADMIN"
        );

        try {
            // ----------- 4. Persist Hospital ----------
            Hospital hospital = Hospital.builder()
                    .name(details.getName())
                    .registrationNumber(details.getRegistrationNumber())
                    .type(hospitalTypeRepository.getReferenceById(typeId))
                    .operationalStatus(HospitalOperationalStatus.ACTIVE)
                    .accessRestriction(HospitalAccessRestriction.NONE)
                    .yearOfEstablishment(details.getYearOfEstablishment())
                    .build();

            Hospital savedHospital = hospitalRepository.save(hospital);

            // ----------- 5. Persist Address ----------
            HospitalAddressRequest addressReq = request.getAddress();
            HospitalAddress address = HospitalAddress.builder()
                    .hospital(savedHospital)
                    .line1(addressReq.getLine1())
                    .line2(addressReq.getLine2())
                    .landmark(addressReq.getLandmark())
                    .city(addressReq.getCity())
                    .district(addressReq.getDistrict())
                    .state(addressReq.getState())
                    .country(addressReq.getCountry())
                    .postalCode(addressReq.getPostalCode())
                    .build();
            addressRepository.save(address);

            // ----------- 6. Persist Contact ----------
            HospitalContact hospitalContact = HospitalContact.builder()
                    .hospital(savedHospital)
                    .primaryPhone(contact.getPrimaryPhone())
                    .secondaryPhone(contact.getSecondaryPhone())
                    .email(contact.getEmail())
                    .website(contact.getWebsite())
                    .emergencyContact(contact.getEmergencyContact())
                    .build();
            contactRepository.save(hospitalContact);

            // ----------- 7. Optional Statutory ----------
            HospitalStatutoryRequest statutoryReq = request.getStatutory();
            if (statutoryReq != null) {
                HospitalStatutory statutory = HospitalStatutory.builder()
                        .hospitalId(savedHospital.getId())
                        .hospital(savedHospital)
                        .gstin(statutoryReq.getGstin())
                        .pan(statutoryReq.getPan())
                        .bankAccountHolder(statutoryReq.getBankAccountHolder())
                        .bankAccountNumber(statutoryReq.getBankAccountNumber())
                        .ifsc(statutoryReq.getIfsc())
                        .build();
                statutoryRepository.save(statutory);
            }

            // ----------- 8. Persist License ----------
            HospitalLicense hospitalLicense = HospitalLicense.builder()
                    .hospital(savedHospital)
                    .licenseNumber(license.getLicenseNumber())
                    .isCurrent(true)
                    .validFrom(license.getValidFrom())
                    .validTo(license.getValidTo())
                    .documentPath(licenseDocumentPath)
                    .build();
            licenseRepository.save(hospitalLicense);

            // ----------- 9. Persist Employee (Hospital Admin) ----------
            Employee employee = Employee.builder()
                    .hospital(savedHospital)
                    .employeeCode(admin.getEmployeeCode())
                    .name(admin.getName())
                    .phone(admin.getPhone())
                    .email(admin.getEmail())
                    .designation(admin.getDesignation())
                    .role("HOSPITAL_ADMIN")
                    .keycloakUserId(keycloakUserId)
                    .build();
            Employee savedEmployee = employeeRepository.save(employee);

            // ----------- 10. Persist HospitalAdmin mapping ----------
            HospitalAdmin hospitalAdmin = HospitalAdmin.builder()
                    .hospitalId(savedHospital.getId())
                    .employeeId(savedEmployee.getId())
                    .build();
            adminRepository.save(hospitalAdmin);

            // ----------- 11. Audit Log ----------
            AuditLog auditLog = AuditLog.builder()
                    .entity("HOSPITAL")
                    .entityId(savedHospital.getId())
                    .action("REGISTERED")
                    .performedAt(LocalDateTime.now())
                    .performedBy(admin.getEmail())
                    .details("Hospital registered via HospitalRegistrationService")
                    .build();
            auditLogRepository.save(auditLog);

            // ----------- 12. Response DTO ----------
            return HospitalRegistrationResponse.builder()
                    .hospitalId(savedHospital.getId())
                    .hospitalName(savedHospital.getName())
                    .registrationNumber(savedHospital.getRegistrationNumber())
                    .operationalStatus(savedHospital.getOperationalStatus().name())
                    .registrationMessage("Hospital registered successfully")
                    .build();
        } catch (RuntimeException ex) {
            keycloakClientService.deleteUser(keycloakUserId);
            throw ex;
        }
    }
}
