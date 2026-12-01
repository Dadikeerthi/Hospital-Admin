package com.hospital.admin.repository;

import com.hospital.admin.entity.OtpVerification;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OtpVerification> findTopByIdentifierAndUsedFalseOrderByCreatedAtDesc(String identifier);

    List<OtpVerification> findAllByIdentifierAndUsedFalse(String identifier);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OtpVerification> findByResetTokenAndUsedFalse(String resetToken);
}
