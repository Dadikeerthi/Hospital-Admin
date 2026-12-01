package com.hospital.admin.controller;

import com.hospital.admin.dto.BlockDateDoctorOptionResponse;
import com.hospital.admin.dto.HospitalDoctorBlockedDateRequest;
import com.hospital.admin.dto.HospitalDoctorBlockedDateResponse;
import com.hospital.admin.service.HospitalBlockDateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/hospital-admin/hospitals/block-dates")
@Tag(name = "Hospital Doctor Block Dates",
        description = "Hospital-scoped block-date records for approved, linked doctors")
public class HospitalBlockDateController {

    private final HospitalBlockDateService blockDateService;

    @Operation(summary = "List approved doctors available for block-date selection",
            description = "Returns only approved doctors linked to the authenticated admin's hospital.")
    @PostMapping("/doctors/list")
    public ResponseEntity<List<BlockDateDoctorOptionResponse>> listEligibleDoctors() {
        return ResponseEntity.ok(blockDateService.listEligibleDoctors());
    }

    @Operation(summary = "List block-date records for a linked doctor",
            description = "Returns HospitalAdmin records for this hospital-doctor association only.")
    @PostMapping("/{associationId}/list")
    public ResponseEntity<List<HospitalDoctorBlockedDateResponse>> listBlockedDates(
            @PathVariable Long associationId) {
        return ResponseEntity.ok(blockDateService.listBlockedDates(associationId));
    }

    @Operation(summary = "Add a block date or date range",
            description = "Stores a hospital-scoped block-date record. It does not update Doctor-Service scheduling.")
    @PostMapping("/{associationId}/add")
    public ResponseEntity<HospitalDoctorBlockedDateResponse> addBlockedDate(
            @PathVariable Long associationId,
            @Valid @RequestBody HospitalDoctorBlockedDateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(blockDateService.addBlockedDate(associationId, request));
    }

    @Operation(summary = "Remove a hospital-scoped block-date record",
            description = "Removes only the specified record belonging to this hospital-doctor association.")
    @PostMapping("/{associationId}/{blockDateId}/remove")
    public ResponseEntity<Void> removeBlockedDate(
            @PathVariable Long associationId,
            @PathVariable Long blockDateId) {
        blockDateService.removeBlockedDate(associationId, blockDateId);
        return ResponseEntity.noContent().build();
    }
}