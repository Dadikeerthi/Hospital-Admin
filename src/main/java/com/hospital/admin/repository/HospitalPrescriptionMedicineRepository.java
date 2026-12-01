package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalPrescriptionMedicine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HospitalPrescriptionMedicineRepository extends JpaRepository<HospitalPrescriptionMedicine, Long> {
    List<HospitalPrescriptionMedicine> findByPrescription_IdOrderBySequenceAsc(Long prescriptionId);
}