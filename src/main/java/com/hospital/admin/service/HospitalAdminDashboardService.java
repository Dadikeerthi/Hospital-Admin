package com.hospital.admin.service;

import com.hospital.admin.dto.HospitalSummaryResponse;
import com.hospital.admin.dto.LicenseRenewalRequest;
import com.hospital.admin.dto.AddDoctorRequest;
import com.hospital.admin.dto.DoctorHospitalResponse;
import com.hospital.admin.dto.DoctorRegistrationLookupResponse;
import com.hospital.admin.dto.UpdateDoctorProfileRequest;

import java.util.List;

/**
 * Service contract for the Hospital Admin dashboard operations.
 */
public interface HospitalAdminDashboardService {
    HospitalSummaryResponse getHospitalSummary(Long hospitalId);
    HospitalSummaryResponse renewLicense(Long hospitalId, LicenseRenewalRequest request, String documentPath);
    DoctorHospitalResponse addOrLinkDoctor(Long hospitalId, AddDoctorRequest request);
    List<DoctorHospitalResponse> getDoctors(Long hospitalId);
    DoctorRegistrationLookupResponse findDoctorByRegistrationId(Long hospitalId, String registrationId);
    DoctorHospitalResponse updateDoctorProfile(Long associationId, UpdateDoctorProfileRequest request);
}
