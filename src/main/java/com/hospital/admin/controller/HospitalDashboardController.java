package com.hospital.admin.controller;

import com.hospital.admin.dto.*;
import com.hospital.admin.service.HospitalAdminDashboardService;
import com.hospital.admin.service.HospitalLicenseStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Hospital admin dashboard endpoints (all Swagger APIs exposed as POST):
 * <ul>
 *   <li>POST /hospitals/summary       – summary / dashboard</li>
 *   <li>POST /hospitals/license/renew – renew license</li>
 *   <li>POST /hospitals/doctors/add   – add or link a doctor</li>
 *   <li>POST /hospitals/doctors/list  – list hospital doctors</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/hospital-admin/hospitals")
@Tag(name = "Hospital Dashboard", description = "Dashboard, license renewal and doctor management")
public class HospitalDashboardController {

    private final HospitalAdminDashboardService dashboardService;
    private final HospitalLicenseStorageService licenseStorageService;

    @Operation(summary = "Get hospital dashboard summary")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dashboard data returned",
                    content = @Content(schema = @Schema(implementation = HospitalSummaryResponse.class))),
            @ApiResponse(responseCode = "404", description = "Hospital not found", content = @Content)
    })
    @PostMapping("/summary")
    public ResponseEntity<HospitalSummaryResponse> getDashboard(@RequestBody @Valid HospitalIdRequest request) {
        return ResponseEntity.ok(dashboardService.getHospitalSummary(request.getHospitalId()));
    }

    @Operation(summary = "Renew hospital license",
               description = "Upload a renewed license document and update the expiry date")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "License renewed successfully",
                    content = @Content(schema = @Schema(implementation = HospitalSummaryResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request or file", content = @Content),
            @ApiResponse(responseCode = "404", description = "Hospital not found", content = @Content)
    })
    @PostMapping(path = "/license/renew",
                 consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
                 produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<HospitalSummaryResponse> renewLicense(
            @RequestPart("request") @Valid LicenseRenewalRequest request,
            @RequestPart("licenseDocument") MultipartFile licenseDocument) {

        String storedPath = licenseStorageService.storeLicense(licenseDocument);
        try {
            return ResponseEntity.ok(dashboardService.renewLicense(request.getHospitalId(), request, storedPath));
        } catch (RuntimeException ex) {
            licenseStorageService.deleteLicense(storedPath);
            throw ex;
        }
    }

    @Operation(summary = "Add or link a doctor to the hospital")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Doctor added / linked",
                    content = @Content(schema = @Schema(implementation = DoctorHospitalResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content),
            @ApiResponse(responseCode = "403", description = "License expired", content = @Content)
    })
    @PostMapping("/doctors/add")
    public ResponseEntity<DoctorHospitalResponse> addDoctor(@RequestBody @Valid AddDoctorRequest request) {
        return ResponseEntity.ok(dashboardService.addOrLinkDoctor(request.getHospitalId(), request));
    }

    @Operation(summary = "List all doctors linked to the hospital")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Doctor list returned")
    })
    @PostMapping("/doctors/list")
    public ResponseEntity<List<DoctorHospitalResponse>> listDoctors(@RequestBody @Valid HospitalIdRequest request) {
        return ResponseEntity.ok(dashboardService.getDoctors(request.getHospitalId()));
    }

    @Operation(summary = "Edit a doctor profile linked to the hospital",
            description = "Updates doctor name, specialisation, phone and email without changing registration or approval data")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Doctor profile updated",
                    content = @Content(schema = @Schema(implementation = DoctorHospitalResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content),
            @ApiResponse(responseCode = "404", description = "Doctor profile not found or not linked to the hospital", content = @Content),
            @ApiResponse(responseCode = "403", description = "Hospital access denied or license expired", content = @Content)
    })
    @PostMapping("/doctors/{associationId}/update")
    public ResponseEntity<DoctorHospitalResponse> updateDoctorProfile(
            @PathVariable Long associationId,
            @RequestBody @Valid UpdateDoctorProfileRequest request) {
        return ResponseEntity.ok(dashboardService.updateDoctorProfile(associationId, request));
    }

    @Operation(summary = "Look up a doctor by registration ID")
    @PostMapping("/doctors/lookup")
    public ResponseEntity<DoctorRegistrationLookupResponse> lookupDoctor(
            @RequestBody @Valid DoctorRegistrationLookupRequest request) {
        return ResponseEntity.ok(dashboardService.findDoctorByRegistrationId(
                request.getHospitalId(), request.getRegistrationId()));
    }
}
