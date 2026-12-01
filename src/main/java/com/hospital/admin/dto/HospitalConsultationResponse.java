package com.hospital.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalConsultationResponse {
    private Long appointmentId;
    private Long sourceAppointmentId;
    private Long doctorProfileId;
    private String doctorName;
    private String specialisation;
    private Long userId;
    private Long familyMemberId;
    private String patientName;
    private LocalDate appointmentDate;
    private LocalTime appointmentTime;
    private String consultationMode;
    private String patientNotes;
    private String status;
    private String appointmentType;
}