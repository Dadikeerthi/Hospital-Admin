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
import java.time.LocalTime;

@Entity
@Table(name = "hospital_appointments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalAppointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_hospital_id", nullable = false)
    private DoctorHospital doctorHospital;

    @Column(name = "source_doctor_id", nullable = false)
    private Long sourceDoctorId;

    @Column(name = "source_appointment_id")
    private Long sourceAppointmentId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "family_member_id")
    private Long familyMemberId;

    @Column(name = "patient_name", nullable = false, length = 255)
    private String patientName;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate appointmentDate;

    @Column(name = "appointment_time")
    private LocalTime appointmentTime;

    @Column(name = "consultation_mode", length = 20)
    private String consultationMode;

    @Column(name = "patient_notes", columnDefinition = "TEXT")
    private String patientNotes;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "appointment_type", length = 30)
    private String appointmentType;

    @Column(name = "demo_key", unique = true, length = 64)
    private String demoKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}