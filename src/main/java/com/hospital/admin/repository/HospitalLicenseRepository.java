package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalLicense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HospitalLicenseRepository extends JpaRepository<HospitalLicense, Long> {
    boolean existsByLicenseNumber(String licenseNumber);
    Optional<HospitalLicense> findByHospitalIdAndIsCurrentTrue(Long hospitalId);
}
