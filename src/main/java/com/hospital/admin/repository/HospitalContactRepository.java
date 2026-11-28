package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalContact;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HospitalContactRepository extends JpaRepository<HospitalContact, Long> {
    boolean existsByPrimaryPhone(String primaryPhone);
    boolean existsByEmail(String email);
    Optional<HospitalContact> findByHospitalId(Long hospitalId);
}
