package com.hospital.admin.service;

import com.hospital.admin.dto.HospitalRegistrationRequest;
import com.hospital.admin.dto.HospitalRegistrationResponse;

/**
 * Service interface that handles the registration of a new Hospital and its first Hospital Admin.
 * <p>
 * The implementation is responsible for validating the request, persisting the Hospital and related
 * entities (address, contact, license, statutory info, employee, admin mapping and audit log) and
 * returning a {@link HospitalRegistrationResponse} containing the key registration details.
 * </p>
 */
public interface HospitalRegistrationService {

    /**
     * Registers a new Hospital together with its first Hospital Admin.
     *
     * @param request the registration request containing hospital, address, contact, license,
     *                optional statutory information and the first admin details
     * @param licenseDocumentPath the file system path where the uploaded license document is stored;
     *                           this path will be persisted in the {@code HospitalLicense} entity
     * @return a response DTO with the created hospital identifier and registration summary
     */
    HospitalRegistrationResponse register(HospitalRegistrationRequest request, String licenseDocumentPath);
}
