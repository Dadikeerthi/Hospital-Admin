package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalPrescriptionResponse {
    private Long id;
    private Long sourceMedicalRecordId;
    private Long appointmentId;
    private Long userId;
    private Long familyMemberId;
    private String memberName;
    private String reportName;
    private String hospitalName;
    private Long recordTypeId;
    private Long categoryId;
    private String doctorName;
    private LocalDate testDate;
    private String dosage;
    private String duration;
    private Integer durationDays;
    private String notes;
    private String summary;
    private String tags;
    private String status;
    private LocalDateTime createdAt;
    private List<HospitalPrescriptionMedicineResponse> medicines;
    private List<HospitalPrescriptionFileResponse> files;
}