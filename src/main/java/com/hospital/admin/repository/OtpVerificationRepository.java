package com.hospital.admin.repository;

import com.hospital.admin.entity.OtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {
    Optional<OtpVerification> findTopByIdentifierAndUsedFalseOrderByCreatedAtDesc(String identifier);
    Optional<OtpVerification> findByResetTokenAndUsedFalse(String resetToken);
}
