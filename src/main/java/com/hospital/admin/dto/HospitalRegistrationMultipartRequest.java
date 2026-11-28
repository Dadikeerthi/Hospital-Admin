package com.hospital.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

/** OpenAPI model for the multipart hospital registration request. */
@Data
@Schema(name = "HospitalRegistrationMultipartRequest")
public class HospitalRegistrationMultipartRequest {

    @Schema(description = "Hospital registration data as JSON")
    private HospitalRegistrationRequest request;

    @Schema(type = "string", format = "binary",
            description = "License document (PDF, JPG, JPEG, PNG), maximum 10 MB")
    private MultipartFile licenseDocument;
}
