package com.hospital.admin.repository;

import com.hospital.admin.entity.HospitalDoctorBlockedDate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HospitalDoctorBlockedDateRepository extends JpaRepository<HospitalDoctorBlockedDate, Long> {

    List<HospitalDoctorBlockedDate> findByDoctorHospital_IdOrderByStartDateAsc(Long doctorHospitalId);

    boolean existsByDoctorHospital_IdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long doctorHospitalId, LocalDate requestedEndDate, LocalDate requestedStartDate);

    Optional<HospitalDoctorBlockedDate> findByIdAndDoctorHospital_Id(Long id, Long doctorHospitalId);
}