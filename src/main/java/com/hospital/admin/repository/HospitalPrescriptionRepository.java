package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalPrescription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HospitalPrescriptionRepository extends JpaRepository<HospitalPrescription, Long> {
    List<HospitalPrescription> findByAppointment_IdOrderByCreatedAtDesc(Long appointmentId);
    boolean existsByDemoKey(String demoKey);
}