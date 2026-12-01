package com.hospital.admin.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalDoctorBlockedDateRequest {

    public enum Type {
        SINGLE,
        RANGE
    }

    @NotNull(message = "Type is required")
    private Type type;

    @NotNull(message = "Start date is required")
    @JsonFormat(pattern = "dd-MM-yyyy")
    @Schema(type = "string", example = "30-11-2026", description = "Start date in dd-MM-yyyy")
    private LocalDate startDate;

    @JsonFormat(pattern = "dd-MM-yyyy")
    @Schema(type = "string", example = "30-11-2026", description = "End date in dd-MM-yyyy. Required for RANGE.")
    private LocalDate endDate;

    @NotBlank(message = "Reason is required")
    @Size(max = 100, message = "Reason must be 100 characters or less")
    private String reason;

    @Size(max = 500, message = "Note must be 500 characters or less")
    private String note;
}