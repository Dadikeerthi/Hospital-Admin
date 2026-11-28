package com.hospital.admin.repository;

import com.hospital.admin.entity.Hospital;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HospitalRepository extends JpaRepository<Hospital, Long> {
    boolean existsByRegistrationNumber(String registrationNumber);
    boolean existsById(Long id);
}
