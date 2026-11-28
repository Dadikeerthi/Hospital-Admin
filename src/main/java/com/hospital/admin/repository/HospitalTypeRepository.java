package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HospitalTypeRepository extends JpaRepository<HospitalType, Long> {
    boolean existsById(Long id);
}
