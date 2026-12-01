package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalAppointment;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface HospitalAppointmentRepository extends JpaRepository<HospitalAppointment, Long> {

    @Query("""
            select appointment from HospitalAppointment appointment
            join fetch appointment.doctorHospital association
            join fetch association.doctorProfile profile
            where association.hospital.id = :hospitalId
              and association.associationStatus = :associationStatus
              and profile.approvalStatus = :approvalStatus
              and (:doctorName is null or lower(profile.doctorName) like lower(concat('%', :doctorName, '%')))
              and (:patientName is null or lower(appointment.patientName) like lower(concat('%', :patientName, '%')))
            order by appointment.appointmentDate desc, appointment.appointmentTime desc, appointment.id desc
            """)
    List<HospitalAppointment> findVisibleAppointments(
            @Param("hospitalId") Long hospitalId,
            @Param("associationStatus") DoctorHospitalAssociationStatus associationStatus,
            @Param("approvalStatus") DoctorApprovalStatus approvalStatus,
            @Param("doctorName") String doctorName,
            @Param("patientName") String patientName,
            Pageable pageable);

    @Query("""
            select appointment from HospitalAppointment appointment
            join fetch appointment.doctorHospital association
            join fetch association.doctorProfile profile
            where appointment.id = :appointmentId
              and association.hospital.id = :hospitalId
              and association.associationStatus = :associationStatus
              and profile.approvalStatus = :approvalStatus
            """)
    Optional<HospitalAppointment> findVisibleAppointment(
            @Param("appointmentId") Long appointmentId,
            @Param("hospitalId") Long hospitalId,
            @Param("associationStatus") DoctorHospitalAssociationStatus associationStatus,
            @Param("approvalStatus") DoctorApprovalStatus approvalStatus);

    Optional<HospitalAppointment> findByDemoKey(String demoKey);
    boolean existsByDemoKey(String demoKey);
}