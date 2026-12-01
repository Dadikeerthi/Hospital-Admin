package com.hospital.admin.controller;

import com.hospital.admin.dto.HospitalConsultationListRequest;
import com.hospital.admin.dto.HospitalConsultationResponse;
import com.hospital.admin.dto.HospitalPrescriptionResponse;
import com.hospital.admin.service.HospitalClinicalDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/hospital-admin/hospitals")
@Tag(name = "Hospital Consultations and Prescriptions",
        description = "Read hospital-scoped local consultation and prescription records")
public class HospitalClinicalDataController {

    private final HospitalClinicalDataService clinicalDataService;

    @Operation(summary = "List consultations for linked approved hospital doctors",
            description = "Consultations are represented by appointment records. Hospital scope is derived from the signed-in admin.")
    @PostMapping("/consultations/list")
    public ResponseEntity<List<HospitalConsultationResponse>> listConsultations(
            @RequestBody @Valid HospitalConsultationListRequest request) {
        return ResponseEntity.ok(clinicalDataService.listConsultations(
                request.getDoctorName(), request.getPatientName(), request.getPage(), request.getSize()));
    }

    @Operation(summary = "Get consultation details",
            description = "Returns one appointment-backed consultation only when its doctor is approved and linked to this hospital.")
    @PostMapping("/consultations/{appointmentId}/details")
    public ResponseEntity<HospitalConsultationResponse> getConsultation(@PathVariable Long appointmentId) {
        return ResponseEntity.ok(clinicalDataService.getConsultation(appointmentId));
    }

    @Operation(summary = "List prescriptions for a consultation",
            description = "Returns prescription records, medicine rows and safe file metadata; stored file paths are not exposed.")
    @PostMapping("/consultations/{appointmentId}/prescriptions/list")
    public ResponseEntity<List<HospitalPrescriptionResponse>> getPrescriptions(@PathVariable Long appointmentId) {
        return ResponseEntity.ok(clinicalDataService.getPrescriptions(appointmentId));
    }
}