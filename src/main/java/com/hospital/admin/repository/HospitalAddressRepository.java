package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HospitalAddressRepository extends JpaRepository<HospitalAddress, Long> {
    Optional<HospitalAddress> findByHospitalId(Long hospitalId);
}
