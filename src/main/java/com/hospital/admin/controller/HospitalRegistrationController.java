package com.hospital.admin.controller;

import com.hospital.admin.dto.HospitalRegistrationRequest;
import com.hospital.admin.dto.HospitalRegistrationResponse;
import com.hospital.admin.dto.HospitalRegistrationMultipartRequest;
import com.hospital.admin.entity.HospitalType;
import com.hospital.admin.repository.HospitalTypeRepository;
import com.hospital.admin.service.HospitalLicenseStorageService;
import com.hospital.admin.service.HospitalRegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Encoding;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST controller for hospital registration and master hospital types.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/hospital-admin")
@Tag(name = "Hospital Registration", description = "Endpoints for registering hospitals and listing hospital types")
public class HospitalRegistrationController {

    private final HospitalRegistrationService registrationService;
    private final HospitalLicenseStorageService licenseStorageService;
    private final HospitalTypeRepository hospitalTypeRepository;
    @Operation(summary = "Register a new hospital",
            description = "Creates a hospital, its Keycloak admin user, and stores the license file",
            requestBody = @RequestBody(required = true, content = @Content(
                    mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(implementation = HospitalRegistrationMultipartRequest.class),
                    encoding = @Encoding(name = "request", contentType = MediaType.APPLICATION_JSON_VALUE))))
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Hospital registered successfully",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = HospitalRegistrationResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request or license file", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content)
    })
    @PostMapping(
            path = "/registrations/add",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<HospitalRegistrationResponse> registerHospital(
            @RequestPart("request") @Valid HospitalRegistrationRequest request,
            @Parameter(description = "License document (PDF, JPG, JPEG, PNG) – max 10 MB", required = true,
                    content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                            schema = @Schema(type = "string", format = "binary")))
            @RequestPart("licenseDocument") MultipartFile licenseDocument) {
        String storedPath = licenseStorageService.storeLicense(licenseDocument);
        try {
            HospitalRegistrationResponse response = registrationService.register(request, storedPath);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (RuntimeException ex) {
            licenseStorageService.deleteLicense(storedPath);
            throw ex;
        }
    }

    @Operation(summary = "List hospital types", description = "Returns the master list of hospital types")
    @ApiResponse(responseCode = "200", description = "Hospital types returned")
    @PostMapping(path = "/hospital-types/list", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<HospitalType>> listHospitalTypes() {
        return ResponseEntity.ok(hospitalTypeRepository.findAll());
    }
}
