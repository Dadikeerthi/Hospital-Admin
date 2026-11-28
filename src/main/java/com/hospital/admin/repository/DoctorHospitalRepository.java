package com.hospital.admin.repository;

import com.hospital.admin.entity.DoctorHospital;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DoctorHospitalRepository extends JpaRepository<DoctorHospital, Long> {
    List<DoctorHospital> findByHospitalId(Long hospitalId);
    List<DoctorHospital> findByDoctorId(Long doctorId);
    boolean existsByDoctorIdAndHospitalId(Long doctorId, Long hospitalId);
}
