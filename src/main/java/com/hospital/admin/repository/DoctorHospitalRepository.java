package com.hospital.admin.repository;

import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorHospitalRepository extends JpaRepository<DoctorHospital, Long> {
    List<DoctorHospital> findByHospitalId(Long hospitalId);
    Optional<DoctorHospital> findByIdAndHospitalId(Long id, Long hospitalId);
    Optional<DoctorHospital> findByHospitalIdAndDoctorProfile_Id(Long hospitalId, Long doctorProfileId);
    List<DoctorHospital> findByDoctorId(Long doctorId);
    boolean existsByDoctorIdAndHospitalId(Long doctorId, Long hospitalId);
    boolean existsByHospitalIdAndDoctorProfile_Id(Long hospitalId, Long doctorProfileId);
    List<DoctorHospital> findByDoctorProfile_Id(Long doctorProfileId);
    List<DoctorHospital> findByDoctorProfile_IdAndAssociationStatus(
            Long doctorProfileId, DoctorHospitalAssociationStatus associationStatus);

    @Query("""
            select association from DoctorHospital association
            join fetch association.doctorProfile profile
            where association.hospital.id = :hospitalId
              and association.associationStatus = :associationStatus
              and profile.approvalStatus = :approvalStatus
              and association.doctorId is not null
              and profile.externalDoctorId = association.doctorId
            order by profile.doctorName
            """)
    List<DoctorHospital> findEligibleDoctorsForBlockDates(
            @Param("hospitalId") Long hospitalId,
            @Param("associationStatus") DoctorHospitalAssociationStatus associationStatus,
            @Param("approvalStatus") DoctorApprovalStatus approvalStatus);

    @Query("""
            select association from DoctorHospital association
            join fetch association.doctorProfile profile
            where association.id = :associationId
              and association.hospital.id = :hospitalId
              and association.associationStatus = :associationStatus
              and profile.approvalStatus = :approvalStatus
              and association.doctorId is not null
              and profile.externalDoctorId = association.doctorId
            """)
    Optional<DoctorHospital> findEligibleDoctorForBlockDate(
            @Param("associationId") Long associationId,
            @Param("hospitalId") Long hospitalId,
            @Param("associationStatus") DoctorHospitalAssociationStatus associationStatus,
            @Param("approvalStatus") DoctorApprovalStatus approvalStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select association from DoctorHospital association
            join fetch association.doctorProfile profile
            where association.id = :associationId
              and association.hospital.id = :hospitalId
              and association.associationStatus = :associationStatus
              and profile.approvalStatus = :approvalStatus
              and association.doctorId is not null
              and profile.externalDoctorId = association.doctorId
            """)
    Optional<DoctorHospital> findEligibleDoctorForBlockDateUpdate(
            @Param("associationId") Long associationId,
            @Param("hospitalId") Long hospitalId,
            @Param("associationStatus") DoctorHospitalAssociationStatus associationStatus,
            @Param("approvalStatus") DoctorApprovalStatus approvalStatus);
}
