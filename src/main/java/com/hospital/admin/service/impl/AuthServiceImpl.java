package com.hospital.admin.service.impl;

import com.hospital.admin.dto.LoginRequest;
import com.hospital.admin.dto.LoginResponse;
import com.hospital.admin.entity.AuditLog;
import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.OtpVerification;
import com.hospital.admin.exception.AuthenticationException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.AuditLogRepository;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalAdminRepository;
import com.hospital.admin.repository.OtpVerificationRepository;
import com.hospital.admin.service.AuthService;
import com.hospital.admin.service.KeycloakClientService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Authenticates Hospital Admin employees via Keycloak and manages the
 * OTP-verified forgot/reset password flow (updating passwords in Keycloak only).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final EmployeeRepository employeeRepository;
    private final HospitalAdminRepository hospitalAdminRepository;
    private final OtpVerificationRepository otpVerificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final KeycloakClientService keycloakClientService;
    private final PasswordEncoder passwordEncoder;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${app.otp.use-fixed:true}")
    private boolean useFixedOtp;

    @Value("${app.otp.fixed-code:123456}")
    private String fixedOtpCode;

    @Value("${app.otp.expiry-minutes:10}")
    private long otpExpiryMinutes;

    @Value("${app.otp.max-attempts:5}")
    private int otpMaxAttempts;

    @Override
    public LoginResponse login(LoginRequest request) {
        String identifier = request.getIdentifier().trim();

        Employee employee = employeeRepository.findByEmailOrPhone(identifier, identifier)
                .orElseThrow(() -> new AuthenticationException("Invalid credentials"));

        Map<String, Object> tokenResp = keycloakClientService.login(employee.getEmail(), request.getPassword());

        Long hospitalId = hospitalAdminRepository.findByEmployeeId(employee.getId())
                .map(ha -> ha.getHospitalId())
                .orElse(employee.getHospital() != null ? employee.getHospital().getId() : null);

        String accessToken = String.valueOf(tokenResp.get("access_token"));
        long expiresIn = tokenResp.get("expires_in") instanceof Number num ? num.longValue() : 300L;

        return LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .employeeId(employee.getId())
                .hospitalId(hospitalId)
                .name(employee.getName())
                .role(employee.getRole())
                .build();
    }

    @Override
    @Transactional
    public void forgotPassword(String identifier) {
        String normalized = identifier.trim();
        Employee employee = employeeRepository.findByEmailOrPhone(normalized, normalized)
                .orElseThrow(() -> new ResourceNotFoundException("No employee found with identifier: " + normalized));

        // Invalidate any previous unused OTPs for this identifier
        otpVerificationRepository.findTopByIdentifierAndUsedFalseOrderByCreatedAtDesc(normalized)
                .ifPresent(prev -> {
                    prev.setUsed(true);
                    otpVerificationRepository.save(prev);
                });

        String rawOtp = useFixedOtp
                ? fixedOtpCode
                : String.format("%06d", RANDOM.nextInt(1_000_000));

        OtpVerification record = OtpVerification.builder()
                .employeeId(employee.getId())
                .identifier(normalized)
                .otpHash(passwordEncoder.encode(rawOtp))
                .expiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes))
                .attempts(0)
                .maxAttempts(otpMaxAttempts)
                .verified(false)
                .used(false)
                .build();
        otpVerificationRepository.save(record);

        if (useFixedOtp) {
            log.info("Development fixed OTP initiated for identifier {}", normalized);
        } else {
            log.info("OTP generated for identifier {} (delivery integration pending)", normalized);
        }
    }

    @Override
    @Transactional
    public String verifyOtp(String identifier, String otp) {
        String normalized = identifier.trim();
        OtpVerification record = otpVerificationRepository
                .findTopByIdentifierAndUsedFalseOrderByCreatedAtDesc(normalized)
                .orElseThrow(() -> new IllegalArgumentException("No active OTP request found"));

        if (Boolean.TRUE.equals(record.getUsed())) {
            throw new IllegalArgumentException("OTP has already been used");
        }
        if (record.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("OTP has expired");
        }
        if (record.getAttempts() >= record.getMaxAttempts()) {
            throw new IllegalArgumentException("Maximum OTP verification attempts exceeded");
        }

        if (!passwordEncoder.matches(otp.trim(), record.getOtpHash())) {
            record.setAttempts(record.getAttempts() + 1);
            otpVerificationRepository.save(record);
            throw new IllegalArgumentException("Invalid OTP");
        }

        String resetToken = UUID.randomUUID().toString();
        record.setVerified(true);
        record.setResetToken(resetToken);
        otpVerificationRepository.save(record);

        return resetToken;
    }

    @Override
    @Transactional
    public void resetPassword(String resetToken, String newPassword, String confirmPassword) {
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match");
        }

        OtpVerification record = otpVerificationRepository.findByResetTokenAndUsedFalse(resetToken)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or already used reset token"));

        if (!Boolean.TRUE.equals(record.getVerified())) {
            throw new IllegalArgumentException("OTP verification has not been completed");
        }
        if (record.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Reset token has expired");
        }

        Employee employee = employeeRepository.findById(record.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        if (employee.getKeycloakUserId() == null || employee.getKeycloakUserId().isBlank()) {
            throw new IllegalStateException("Employee is not linked to a Keycloak user");
        }

        // Update password in Keycloak only (never stored in local DB)
        keycloakClientService.resetUserPassword(employee.getKeycloakUserId(), newPassword);

        record.setUsed(true);
        otpVerificationRepository.save(record);

        auditLogRepository.save(AuditLog.builder()
                .entity("EMPLOYEE")
                .entityId(employee.getId())
                .action("PASSWORD_RESET")
                .performedAt(LocalDateTime.now())
                .performedBy(employee.getEmail())
                .details("Password reset via OTP verification in Keycloak")
                .build());
    }
}
