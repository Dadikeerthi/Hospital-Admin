package com.hospital.admin.service;

import com.hospital.admin.dto.HospitalConsultationResponse;
import com.hospital.admin.dto.HospitalPrescriptionResponse;
import com.hospital.admin.entity.HospitalAppointment;
import com.hospital.admin.entity.HospitalPrescription;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.HospitalAppointmentRepository;
import com.hospital.admin.repository.HospitalPrescriptionFileRepository;
import com.hospital.admin.repository.HospitalPrescriptionMedicineRepository;
import com.hospital.admin.repository.HospitalPrescriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class HospitalClinicalDataService {

    private static final int MAX_PAGE_SIZE = 100;

    private final HospitalAdminAccessService accessService;
    private final HospitalAppointmentRepository appointmentRepository;
    private final HospitalPrescriptionRepository prescriptionRepository;
    private final HospitalPrescriptionMedicineRepository medicineRepository;
    private final HospitalPrescriptionFileRepository fileRepository;

    @Transactional(readOnly = true)
    public List<HospitalConsultationResponse> listConsultations(
            String doctorName, String patientName, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page must be non-negative and size must be between 1 and 100");
        }

        Long hospitalId = accessService.requireCurrentHospitalId();
        return appointmentRepository.findVisibleAppointments(
                        hospitalId,
                        DoctorHospitalAssociationStatus.LINKED,
                        DoctorApprovalStatus.APPROVED,
                        normalizeFilter(doctorName),
                        normalizeFilter(patientName),
                        PageRequest.of(page, size))
                .stream()
                .map(this::toConsultationResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public HospitalConsultationResponse getConsultation(Long appointmentId) {
        HospitalAppointment appointment = findVisibleAppointment(appointmentId);
        return toConsultationResponse(appointment);
    }

    @Transactional(readOnly = true)
    public List<HospitalPrescriptionResponse> getPrescriptions(Long appointmentId) {
        HospitalAppointment appointment = findVisibleAppointment(appointmentId);
        return prescriptionRepository.findByAppointment_IdOrderByCreatedAtDesc(appointment.getId())
                .stream()
                .map(this::toPrescriptionResponse)
                .toList();
    }

    private HospitalAppointment findVisibleAppointment(Long appointmentId) {
        Long hospitalId = accessService.requireCurrentHospitalId();
        return appointmentRepository.findVisibleAppointment(
                        appointmentId,
                        hospitalId,
                        DoctorHospitalAssociationStatus.LINKED,
                        DoctorApprovalStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found for this hospital"));
    }

    private HospitalConsultationResponse toConsultationResponse(HospitalAppointment appointment) {
        var profile = appointment.getDoctorHospital().getDoctorProfile();
        return HospitalConsultationResponse.builder()
                .appointmentId(appointment.getId())
                .sourceAppointmentId(appointment.getSourceAppointmentId())
                .doctorProfileId(profile.getId())
                .doctorName(profile.getDoctorName())
                .specialisation(profile.getSpecialisation())
                .userId(appointment.getUserId())
                .familyMemberId(appointment.getFamilyMemberId())
                .patientName(appointment.getPatientName())
                .appointmentDate(appointment.getAppointmentDate())
                .appointmentTime(appointment.getAppointmentTime())
                .consultationMode(appointment.getConsultationMode())
                .patientNotes(appointment.getPatientNotes())
                .status(appointment.getStatus())
                .appointmentType(appointment.getAppointmentType())
                .build();
    }

    private HospitalPrescriptionResponse toPrescriptionResponse(HospitalPrescription prescription) {
        return HospitalPrescriptionResponse.builder()
                .id(prescription.getId())
                .sourceMedicalRecordId(prescription.getSourceMedicalRecordId())
                .appointmentId(prescription.getAppointment().getId())
                .userId(prescription.getUserId())
                .familyMemberId(prescription.getFamilyMemberId())
                .memberName(prescription.getMemberName())
                .reportName(prescription.getReportName())
                .hospitalName(prescription.getHospitalName())
                .recordTypeId(prescription.getRecordTypeId())
                .categoryId(prescription.getCategoryId())
                .doctorName(prescription.getDoctorName())
                .testDate(prescription.getTestDate())
                .dosage(prescription.getDosage())
                .duration(prescription.getDuration())
                .durationDays(prescription.getDurationDays())
                .notes(prescription.getNotes())
                .summary(prescription.getSummary())
                .tags(prescription.getTags())
                .status(prescription.getStatus())
                .createdAt(prescription.getCreatedAt())
                .medicines(medicineRepository.findByPrescription_IdOrderBySequenceAsc(prescription.getId()).stream()
                        .map(medicine -> com.hospital.admin.dto.HospitalPrescriptionMedicineResponse.builder()
                                .id(medicine.getId())
                                .medicineName(medicine.getMedicineName())
                                .frequency(medicine.getFrequency())
                                .dosage(medicine.getDosage())
                                .durationDays(medicine.getDurationDays())
                                .medicationForm(medicine.getMedicationForm())
                                .sequence(medicine.getSequence())
                                .build())
                        .toList())
                .files(fileRepository.findByPrescription_IdOrderByIdAsc(prescription.getId()).stream()
                        .map(file -> com.hospital.admin.dto.HospitalPrescriptionFileResponse.builder()
                                .id(file.getId())
                                .fileName(file.getFileName())
                                .fileType(file.getFileType())
                                .fileSize(file.getFileSize())
                                .build())
                        .toList())
                .build();
    }

    private String normalizeFilter(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}