package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalPrescriptionMedicineResponse {
    private Long id;
    private String medicineName;
    private String frequency;
    private String dosage;
    private Integer durationDays;
    private String medicationForm;
    private Integer sequence;
}