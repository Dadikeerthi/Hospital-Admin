package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalPrescriptionFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HospitalPrescriptionFileRepository extends JpaRepository<HospitalPrescriptionFile, Long> {
    List<HospitalPrescriptionFile> findByPrescription_IdOrderByIdAsc(Long prescriptionId);
}