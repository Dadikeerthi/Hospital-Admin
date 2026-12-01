package com.hospital.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "hospital_prescriptions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalPrescription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id", nullable = false)
    private HospitalAppointment appointment;

    @Column(name = "source_medical_record_id", unique = true)
    private Long sourceMedicalRecordId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "family_member_id")
    private Long familyMemberId;

    @Column(name = "member_name", length = 100)
    private String memberName;

    @Column(name = "report_name", nullable = false, length = 255)
    private String reportName;

    @Column(name = "hospital_name", length = 255)
    private String hospitalName;

    @Column(name = "record_type_id", nullable = false)
    private Long recordTypeId;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "doctor_name", length = 255)
    private String doctorName;

    @Column(name = "test_date", nullable = false)
    private LocalDate testDate;

    @Column(name = "dosage", length = 100)
    private String dosage;

    @Column(name = "duration", length = 100)
    private String duration;

    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "tags", length = 500)
    private String tags;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "demo_key", unique = true, length = 64)
    private String demoKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}