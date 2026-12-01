package com.hospital.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@Schema(description = "Filters and pagination for the hospital consultation list")
public class HospitalConsultationListRequest {

    @Schema(description = "Optional doctor-name filter")
    private String doctorName;

    @Schema(description = "Optional patient-name filter")
    private String patientName;

    @Schema(description = "Zero-based page index", defaultValue = "0")
    private int page = 0;

    @Schema(description = "Page size from 1 to 100", defaultValue = "50")
    private int size = 50;
}