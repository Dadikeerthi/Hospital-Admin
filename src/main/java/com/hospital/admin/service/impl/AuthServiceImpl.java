package com.hospital.admin.service.impl;

import com.hospital.admin.config.OtpProperties;
import com.hospital.admin.dto.LoginRequest;
import com.hospital.admin.dto.LoginResponse;
import com.hospital.admin.entity.AuditLog;
import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.OtpVerification;
import com.hospital.admin.enums.HospitalOperationalStatus;
import com.hospital.admin.enums.RoleCodes;
import com.hospital.admin.exception.AuthenticationException;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.AuditLogRepository;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalAdminRepository;
import com.hospital.admin.repository.HospitalRepository;
import com.hospital.admin.repository.OtpVerificationRepository;
import com.hospital.admin.service.AuthService;
import com.hospital.admin.service.KeycloakClientService;
import com.hospital.admin.service.OtpDeliveryService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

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
    private final HospitalRepository hospitalRepository;
    private final OtpVerificationRepository otpVerificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final KeycloakClientService keycloakClientService;
    private final PasswordEncoder passwordEncoder;
    private final JwtDecoder jwtDecoder;
    private final OtpProperties otpProperties;
    private final ObjectProvider<OtpDeliveryService> otpDeliveryServiceProvider;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public LoginResponse login(LoginRequest request) {
        String identifier = request.getIdentifier().trim();

        Optional<Employee> employeeResult = employeeRepository.findByEmailOrPhone(identifier, identifier);
        if (employeeResult.isEmpty()) {
            log.warn("LOGIN_DIAGNOSTIC stage=EMPLOYEE_LOOKUP_FAILED");
            throw new AuthenticationException("Invalid credentials");
        }
        Employee employee = employeeResult.get();

        if (!employee.hasRole(RoleCodes.HOSPITAL_ADMIN)) {
            log.warn("LOGIN_DIAGNOSTIC stage=EMPLOYEE_ROLE_INVALID");
            throw new AuthenticationException("Invalid credentials");
        }

        Long hospitalId = hospitalAdminRepository.findByEmployeeId(employee.getId())
                .map(ha -> ha.getHospitalId())
                .orElse(employee.getHospital() != null ? employee.getHospital().getId() : null);
        if (hospitalId == null) {
            log.warn("LOGIN_DIAGNOSTIC stage=HOSPITAL_MAPPING_FAILED");
            throw new AuthenticationException("Invalid credentials");
        }

        Optional<Hospital> hospitalResult = hospitalRepository.findById(hospitalId);
        if (hospitalResult.isEmpty()) {
            log.warn("LOGIN_DIAGNOSTIC stage=HOSPITAL_MAPPING_FAILED");
            throw new AuthenticationException("Invalid credentials");
        }
        Hospital hospital = hospitalResult.get();
        if (hospital.getOperationalStatus() != HospitalOperationalStatus.ACTIVE) {
            log.warn("LOGIN_DIAGNOSTIC stage=HOSPITAL_INACTIVE");
            throw new AuthenticationException("Invalid credentials");
        }

        Map<String, Object> tokenResp = keycloakClientService.login(employee.getEmail(), request.getPassword());
        Object tokenValue = tokenResp != null ? tokenResp.get("access_token") : null;
        if (!(tokenValue instanceof String accessToken) || accessToken.isBlank()) {
            log.warn("LOGIN_DIAGNOSTIC stage=KEYCLOAK_TOKEN_RESPONSE_INVALID");
            throw new AuthenticationException("Invalid credentials");
        }
        log.info("LOGIN_DIAGNOSTIC stage=KEYCLOAK_TOKEN_SUCCESS");

        Jwt decodedToken;
        try {
            decodedToken = jwtDecoder.decode(accessToken);
        } catch (JwtException e) {
            log.warn("LOGIN_DIAGNOSTIC stage=KEYCLOAK_TOKEN_VALIDATION_FAILED");
            throw new AuthenticationException("Invalid credentials");
        }
        if (!hasHospitalAdminRealmRole(decodedToken)) {
            log.warn("LOGIN_DIAGNOSTIC stage=KEYCLOAK_ROLE_MISSING");
            throw new AuthenticationException("Invalid credentials");
        }
        if (employee.getKeycloakUserId() == null
                || !employee.getKeycloakUserId().equals(decodedToken.getSubject())) {
            log.warn("LOGIN_DIAGNOSTIC stage=KEYCLOAK_SUBJECT_MISMATCH");
            throw new AuthenticationException("Invalid credentials");
        }

        long expiresIn = tokenResp.get("expires_in") instanceof Number num ? num.longValue() : 300L;

        LoginResponse response = LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .employeeId(employee.getId())
                .hospitalId(hospitalId)
                .name(employee.getName())
                .role(employee.getRole())
                .build();
        log.info("LOGIN_DIAGNOSTIC stage=LOGIN_SUCCESS");
        return response;
    }

    private boolean hasHospitalAdminRealmRole(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return false;
        }
        return roles.contains("HOSPITAL_ADMIN");
    }

    @Override
    @Transactional
    public void forgotPassword(String identifier) {
        String normalized = identifier.trim();
        Employee employee = employeeRepository.findByEmailOrPhone(normalized, normalized)
                .orElseThrow(() -> new ResourceNotFoundException("No employee found with identifier: " + normalized));

        OtpDeliveryService deliveryService = null;
        if (!otpProperties.isUseFixed()) {
            deliveryService = otpDeliveryServiceProvider.getIfAvailable();
            if (deliveryService == null) {
                throw new IllegalStateException("OTP delivery is not configured");
            }
        }

        List<OtpVerification> previousRequests = otpVerificationRepository
                .findAllByIdentifierAndUsedFalse(normalized);
        previousRequests.forEach(previous -> previous.setUsed(true));
        otpVerificationRepository.saveAll(previousRequests);

        String rawOtp = otpProperties.isUseFixed()
                ? otpProperties.getFixedCode()
                : String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));

        OtpVerification record = OtpVerification.builder()
                .employeeId(employee.getId())
                .identifier(normalized)
                .otpHash(passwordEncoder.encode(rawOtp))
                .expiresAt(LocalDateTime.now().plusMinutes(otpProperties.getExpiryMinutes()))
                .attempts(0)
                .maxAttempts(otpProperties.getMaxAttempts())
                .verified(false)
                .used(false)
                .build();
        otpVerificationRepository.save(record);

        if (deliveryService != null) {
            deliveryService.sendOtp(normalized, rawOtp);
        }
    }

    @Override
    @Transactional(dontRollbackOn = IllegalArgumentException.class)
    public String verifyOtp(String identifier, String otp) {
        String normalized = identifier.trim();
        OtpVerification record = otpVerificationRepository
                .findTopByIdentifierAndUsedFalseOrderByCreatedAtDesc(normalized)
                .orElseThrow(() -> new IllegalArgumentException("No active OTP request found"));

        if (Boolean.TRUE.equals(record.getUsed())) {
            throw new IllegalArgumentException("OTP has already been used");
        }
        if (Boolean.TRUE.equals(record.getVerified())) {
            throw new IllegalArgumentException("OTP has already been used");
        }
        if (!record.getExpiresAt().isAfter(LocalDateTime.now())) {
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

        byte[] tokenBytes = new byte[32];
        RANDOM.nextBytes(tokenBytes);
        String resetToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        record.setVerified(true);
        record.setResetToken(hashResetToken(resetToken));
        otpVerificationRepository.save(record);

        return resetToken;
    }

    @Override
    @Transactional
    public void resetPassword(String resetToken, String newPassword, String confirmPassword) {
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match");
        }

        OtpVerification record = otpVerificationRepository.findByResetTokenAndUsedFalse(hashResetToken(resetToken))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or already used reset token"));

        if (!Boolean.TRUE.equals(record.getVerified())) {
            throw new IllegalArgumentException("OTP verification has not been completed");
        }
        if (!record.getExpiresAt().isAfter(LocalDateTime.now())) {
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

    private String hashResetToken(String resetToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(resetToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
