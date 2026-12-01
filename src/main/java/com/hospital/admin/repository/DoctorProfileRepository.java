package com.hospital.admin.repository;

import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.enums.DoctorApprovalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, Long> {
    Optional<DoctorProfile> findByRegistrationId(String registrationId);
    List<DoctorProfile> findByApprovalStatusOrderByCreatedAtAsc(DoctorApprovalStatus approvalStatus);
    boolean existsByExternalDoctorId(Long externalDoctorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select profile from DoctorProfile profile where profile.id = :id")
    Optional<DoctorProfile> findByIdForUpdate(@Param("id") Long id);
}