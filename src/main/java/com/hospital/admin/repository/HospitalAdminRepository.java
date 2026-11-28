package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalAdmin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HospitalAdminRepository extends JpaRepository<HospitalAdmin, Long> {
    boolean existsByHospitalId(Long hospitalId);
    boolean existsByEmployeeId(Long employeeId);
    Optional<HospitalAdmin> findByEmployeeId(Long employeeId);
    Optional<HospitalAdmin> findByHospitalId(Long hospitalId);
}
