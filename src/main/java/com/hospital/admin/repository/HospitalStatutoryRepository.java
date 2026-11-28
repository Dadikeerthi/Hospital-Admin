package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalStatutory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HospitalStatutoryRepository extends JpaRepository<HospitalStatutory, Long> {
    // No extra methods needed for registration
}
