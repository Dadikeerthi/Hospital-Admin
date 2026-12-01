package com.hospital.admin.service;

import com.hospital.admin.dto.HospitalConsultationResponse;
import com.hospital.admin.dto.HospitalPrescriptionResponse;
import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.HospitalAppointment;
import com.hospital.admin.entity.HospitalPrescription;
import com.hospital.admin.entity.HospitalPrescriptionFile;
import com.hospital.admin.entity.HospitalPrescriptionMedicine;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.HospitalAppointmentRepository;
import com.hospital.admin.repository.HospitalPrescriptionFileRepository;
import com.hospital.admin.repository.HospitalPrescriptionMedicineRepository;
import com.hospital.admin.repository.HospitalPrescriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HospitalClinicalDataServiceTest {

    private static final Long HOSPITAL_ID = 5L;
    private static final Long APPOINTMENT_ID = 71L;

    @Mock
    private HospitalAdminAccessService accessService;
    @Mock
    private HospitalAppointmentRepository appointmentRepository;
    @Mock
    private HospitalPrescriptionRepository prescriptionRepository;
    @Mock
    private HospitalPrescriptionMedicineRepository medicineRepository;
    @Mock
    private HospitalPrescriptionFileRepository fileRepository;
    @InjectMocks
    private HospitalClinicalDataService clinicalDataService;

    @Test
    void listsOnlyTheAuthenticatedHospitalConsultationsWithFilters() {
        HospitalAppointment appointment = appointment();
        when(accessService.requireCurrentHospitalId()).thenReturn(HOSPITAL_ID);
        when(appointmentRepository.findVisibleAppointments(
                eq(HOSPITAL_ID),
                eq(DoctorHospitalAssociationStatus.LINKED),
                eq(DoctorApprovalStatus.APPROVED),
                eq("Demo Doctor"),
                eq("Demo Patient"),
                any())).thenReturn(List.of(appointment));

        List<HospitalConsultationResponse> response = clinicalDataService.listConsultations(
                " Demo Doctor ", " Demo Patient ", 0, 25);

        assertEquals(1, response.size());
        assertEquals("Demo Doctor", response.get(0).getDoctorName());
        assertEquals("Demo Patient", response.get(0).getPatientName());
        verify(appointmentRepository).findVisibleAppointments(
                eq(HOSPITAL_ID),
                eq(DoctorHospitalAssociationStatus.LINKED),
                eq(DoctorApprovalStatus.APPROVED),
                eq("Demo Doctor"),
                eq("Demo Patient"),
                any());
    }

    @Test
    void hidesConsultationWhenItDoesNotBelongToHospital() {
        when(accessService.requireCurrentHospitalId()).thenReturn(HOSPITAL_ID);
        when(appointmentRepository.findVisibleAppointment(
                APPOINTMENT_ID,
                HOSPITAL_ID,
                DoctorHospitalAssociationStatus.LINKED,
                DoctorApprovalStatus.APPROVED)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> clinicalDataService.getConsultation(APPOINTMENT_ID));
        verify(prescriptionRepository, never()).findByAppointment_IdOrderByCreatedAtDesc(APPOINTMENT_ID);
    }

    @Test
    void returnsPrescriptionAndChildrenOnlyForVisibleConsultation() {
        HospitalAppointment appointment = appointment();
        HospitalPrescription prescription = HospitalPrescription.builder()
                .id(91L)
                .appointment(appointment)
                .userId(8001L)
                .memberName("Demo Patient")
                .reportName("Local Demo Prescription")
                .doctorName("Demo Doctor")
                .testDate(LocalDate.now())
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();
        when(accessService.requireCurrentHospitalId()).thenReturn(HOSPITAL_ID);
        when(appointmentRepository.findVisibleAppointment(
                APPOINTMENT_ID,
                HOSPITAL_ID,
                DoctorHospitalAssociationStatus.LINKED,
                DoctorApprovalStatus.APPROVED)).thenReturn(Optional.of(appointment));
        when(prescriptionRepository.findByAppointment_IdOrderByCreatedAtDesc(APPOINTMENT_ID))
                .thenReturn(List.of(prescription));
        when(medicineRepository.findByPrescription_IdOrderBySequenceAsc(91L)).thenReturn(List.of(
                HospitalPrescriptionMedicine.builder()
                        .id(92L)
                        .medicineName("Demo medicine")
                        .frequency("Demo only")
                        .sequence(1)
                        .build()));
        when(fileRepository.findByPrescription_IdOrderByIdAsc(91L)).thenReturn(List.of(
                HospitalPrescriptionFile.builder()
                        .id(93L)
                        .fileName("demo.pdf")
                        .fileType("application/pdf")
                        .fileSize(0L)
                        .filePath("private/path/not-returned")
                        .build()));

        List<HospitalPrescriptionResponse> response = clinicalDataService.getPrescriptions(APPOINTMENT_ID);

        assertEquals(1, response.size());
        assertEquals("Demo medicine", response.get(0).getMedicines().get(0).getMedicineName());
        assertEquals("demo.pdf", response.get(0).getFiles().get(0).getFileName());
        assertEquals(APPOINTMENT_ID, response.get(0).getAppointmentId());
    }

    @Test
    void rejectsUnboundedPageSize() {
        assertThrows(IllegalArgumentException.class,
                () -> clinicalDataService.listConsultations(null, null, 0, 101));
        verify(accessService, never()).requireCurrentHospitalId();
    }

    private HospitalAppointment appointment() {
        DoctorProfile profile = DoctorProfile.builder()
                .id(41L)
                .doctorName("Demo Doctor")
                .specialisation("General Medicine")
                .approvalStatus(DoctorApprovalStatus.APPROVED)
                .build();
        DoctorHospital association = DoctorHospital.builder()
                .id(51L)
                .hospital(Hospital.builder().id(HOSPITAL_ID).build())
                .doctorProfile(profile)
                .associationStatus(DoctorHospitalAssociationStatus.LINKED)
                .build();
        return HospitalAppointment.builder()
                .id(APPOINTMENT_ID)
                .doctorHospital(association)
                .sourceDoctorId(501L)
                .userId(8001L)
                .patientName("Demo Patient")
                .appointmentDate(LocalDate.now())
                .appointmentTime(LocalTime.of(10, 0))
                .consultationMode("ONLINE")
                .status("CONFIRMED")
                .appointmentType("NEW")
                .build();
    }
}