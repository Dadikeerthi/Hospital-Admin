package com.hospital.admin.service.impl;

import com.hospital.admin.config.OtpProperties;
import com.hospital.admin.dto.LoginRequest;
import com.hospital.admin.dto.LoginResponse;
import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.HospitalAdmin;
import com.hospital.admin.entity.OtpVerification;
import com.hospital.admin.entity.Role;
import com.hospital.admin.enums.HospitalOperationalStatus;
import com.hospital.admin.enums.RoleCodes;
import com.hospital.admin.exception.AuthenticationException;
import com.hospital.admin.repository.AuditLogRepository;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalAdminRepository;
import com.hospital.admin.repository.HospitalRepository;
import com.hospital.admin.repository.OtpVerificationRepository;
import com.hospital.admin.service.KeycloakClientService;
import com.hospital.admin.service.OtpDeliveryService;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private HospitalAdminRepository hospitalAdminRepository;
    @Mock
    private HospitalRepository hospitalRepository;
    @Mock
    private OtpVerificationRepository otpVerificationRepository;
    @Mock
    private AuditLogRepository auditLogRepository;
    @Mock
    private KeycloakClientService keycloakClientService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtDecoder jwtDecoder;
    @Mock
    private OtpProperties otpProperties;
    @Mock
    private ObjectProvider<OtpDeliveryService> otpDeliveryServiceProvider;
    @Mock
    private OtpDeliveryService otpDeliveryService;

    @InjectMocks
    private AuthServiceImpl authService;

    private Employee employee;
    private Hospital hospital;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeEach
    void setUp() {
        Logger logger = (Logger) LoggerFactory.getLogger(AuthServiceImpl.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        logger.addAppender(logAppender);

        hospital = Hospital.builder()
                .id(42L)
                .operationalStatus(HospitalOperationalStatus.ACTIVE)
                .build();
        employee = Employee.builder()
                .id(17L)
                .name("Morgan Admin")
                .email("admin@example.test")
                .phone("5550100")
                .role(RoleCodes.HOSPITAL_ADMIN)
                .roles(Set.of(Role.builder()
                        .code(RoleCodes.HOSPITAL_ADMIN)
                        .enabled(true)
                        .build()))
                .keycloakUserId("keycloak-user-17")
                .hospital(hospital)
                .build();
    }

    @AfterEach
    void tearDown() {
        Logger logger = (Logger) LoggerFactory.getLogger(AuthServiceImpl.class);
        logger.detachAppender(logAppender);
        logAppender.stop();
    }

    @Test
    void returnsAccessTokenAndHospitalForHospitalAdmin() {
        stubEmployeeFound();
        stubActiveHospital();
        stubValidKeycloakLogin();

        LoginResponse response = authService.login(loginRequest());

        assertEquals("mocked-access-token", response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(600, response.getExpiresIn());
        assertEquals(17L, response.getEmployeeId());
        assertEquals(42L, response.getHospitalId());
        assertEquals("HOSPITAL_ADMIN", response.getRole());
        assertLoggedStage("KEYCLOAK_TOKEN_SUCCESS");
        assertLoggedStage("LOGIN_SUCCESS");
    }

    @Test
    void rejectsTokenWithoutHospitalAdminRealmRole() {
        stubEmployeeFound();
        stubActiveHospital();
        when(jwtDecoder.decode("mocked-access-token")).thenReturn(jwtWithRealmRoles("USER"));

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));
        assertLoggedStage("KEYCLOAK_ROLE_MISSING");
    }

    @Test
    void rejectsTokenForDifferentKeycloakUser() {
        stubEmployeeFound();
        stubActiveHospital();
        when(jwtDecoder.decode("mocked-access-token")).thenReturn(Jwt.withTokenValue("mocked-access-token")
                .header("alg", "RS256")
                .subject("different-user")
                .claim("realm_access", Map.of("roles", List.of("HOSPITAL_ADMIN")))
                .build());

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));
        assertLoggedStage("KEYCLOAK_SUBJECT_MISMATCH");
    }

    @Test
    void rejectsEmployeeWithoutHospitalAdminRoleBeforeCallingKeycloak() {
        stubEmployeeFound();
        employee.setRole("DOCTOR");
        employee.setRoles(Set.of());

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));

        verify(keycloakClientService, never()).login(anyString(), anyString());
        assertLoggedStage("EMPLOYEE_ROLE_INVALID");
    }

    @Test
    void rejectsInactiveHospitalBeforeCallingKeycloak() {
        stubEmployeeFound();
        hospital.setOperationalStatus(HospitalOperationalStatus.INACTIVE);
        stubHospitalAssociation();

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));

        verify(keycloakClientService, never()).login(anyString(), anyString());
        assertLoggedStage("HOSPITAL_INACTIVE");
    }

    @Test
    void rejectsInvalidKeycloakCredentials() {
        stubEmployeeFound();
        stubActiveHospital();
        when(keycloakClientService.login("admin@example.test", "test-password"))
                .thenThrow(new AuthenticationException("Invalid credentials"));

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));
    }

    @Test
    void logsWhenEmployeeLookupFails() {
        when(employeeRepository.findByEmailOrPhone("admin@example.test", "admin@example.test"))
                .thenReturn(Optional.empty());

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));

        assertLoggedStage("EMPLOYEE_LOOKUP_FAILED");
    }

    @Test
    void logsWhenHospitalAssociationIsMissing() {
        stubEmployeeFound();
        employee.setHospital(null);
        when(hospitalAdminRepository.findByEmployeeId(17L)).thenReturn(Optional.empty());

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));

        assertLoggedStage("HOSPITAL_MAPPING_FAILED");
    }

    @Test
    void logsWhenHospitalRecordIsMissing() {
        stubEmployeeFound();
        when(hospitalAdminRepository.findByEmployeeId(17L))
                .thenReturn(Optional.of(HospitalAdmin.builder().hospitalId(42L).employeeId(17L).build()));
        when(hospitalRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(AuthenticationException.class, () -> authService.login(loginRequest()));

        assertLoggedStage("HOSPITAL_MAPPING_FAILED");
    }

    @Test
    void storesOnlyHashedFixedOtpWithConfiguredExpiryAndAttemptLimit() {
        when(employeeRepository.findByEmailOrPhone("admin@example.test", "admin@example.test"))
                .thenReturn(Optional.of(employee));
        when(otpProperties.isUseFixed()).thenReturn(true);
        when(otpProperties.getFixedCode()).thenReturn("654321");
        when(otpProperties.getExpiryMinutes()).thenReturn(7L);
        when(otpProperties.getMaxAttempts()).thenReturn(3);
        when(otpVerificationRepository.findAllByIdentifierAndUsedFalse("admin@example.test"))
                .thenReturn(List.of());
        when(passwordEncoder.encode("654321")).thenReturn("hashed-otp-value");

        authService.forgotPassword("admin@example.test");

        ArgumentCaptor<OtpVerification> recordCaptor = ArgumentCaptor.forClass(OtpVerification.class);
        verify(otpVerificationRepository).save(recordCaptor.capture());
        OtpVerification record = recordCaptor.getValue();
        assertEquals("hashed-otp-value", record.getOtpHash());
        assertFalse(record.getOtpHash().contains("654321"));
        assertEquals(3, record.getMaxAttempts());
        assertTrue(record.getExpiresAt().isAfter(LocalDateTime.now().plusMinutes(6)));
        assertTrue(record.getExpiresAt().isBefore(LocalDateTime.now().plusMinutes(8)));
        verify(otpDeliveryServiceProvider, never()).getIfAvailable();
    }

    @Test
    void deliversGeneratedOtpThroughConfiguredDeliveryExtension() {
        when(employeeRepository.findByEmailOrPhone("admin@example.test", "admin@example.test"))
                .thenReturn(Optional.of(employee));
        when(otpProperties.isUseFixed()).thenReturn(false);
        when(otpProperties.getExpiryMinutes()).thenReturn(10L);
        when(otpProperties.getMaxAttempts()).thenReturn(5);
        when(otpDeliveryServiceProvider.getIfAvailable()).thenReturn(otpDeliveryService);
        when(otpVerificationRepository.findAllByIdentifierAndUsedFalse("admin@example.test"))
                .thenReturn(List.of());
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-otp-value");

        authService.forgotPassword("admin@example.test");

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpDeliveryService).sendOtp(eq("admin@example.test"), otpCaptor.capture());
        assertTrue(otpCaptor.getValue().matches("\\d{6}"));
    }

    @Test
    void persistsFailedOtpAttemptsAndEnforcesConfiguredMaximum() {
        OtpVerification record = activeOtpRecord(4, 5);
        when(otpVerificationRepository.findTopByIdentifierAndUsedFalseOrderByCreatedAtDesc("admin@example.test"))
                .thenReturn(Optional.of(record));
        when(passwordEncoder.matches("000000", "stored-otp-hash")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> authService.verifyOtp("admin@example.test", "000000"));

        assertEquals(5, record.getAttempts());
        verify(otpVerificationRepository).save(record);
        assertThrows(IllegalArgumentException.class,
                () -> authService.verifyOtp("admin@example.test", "000000"));
        verify(passwordEncoder, times(1)).matches("000000", "stored-otp-hash");
    }

    @Test
    void consumesOtpAfterSuccessfulVerificationAndStoresOnlyResetTokenDigest() {
        OtpVerification record = activeOtpRecord(0, 5);
        when(otpVerificationRepository.findTopByIdentifierAndUsedFalseOrderByCreatedAtDesc("admin@example.test"))
                .thenReturn(Optional.of(record));
        when(passwordEncoder.matches("654321", "stored-otp-hash")).thenReturn(true);

        String resetToken = authService.verifyOtp("admin@example.test", "654321");

        assertTrue(record.getVerified());
        assertFalse(resetToken.equals(record.getResetToken()));
        assertEquals(64, record.getResetToken().length());
        verify(otpVerificationRepository).save(record);
        assertThrows(IllegalArgumentException.class,
                () -> authService.verifyOtp("admin@example.test", "654321"));
        verify(otpVerificationRepository, times(1)).save(record);
    }

    @Test
    void hashesResetTokenBeforeLookupAndOnlyUpdatesPasswordInKeycloak() throws Exception {
        OtpVerification record = activeOtpRecord(0, 5);
        record.setVerified(true);
        Employee linkedEmployee = employee;
        when(otpVerificationRepository.findByResetTokenAndUsedFalse(sha256("one-time-reset-token")))
                .thenReturn(Optional.of(record));
        when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(linkedEmployee));

        authService.resetPassword("one-time-reset-token", "new-password", "new-password");

        verify(keycloakClientService).resetUserPassword("keycloak-user-17", "new-password");
        assertTrue(record.getUsed());
        verify(otpVerificationRepository).save(record);
    }

    private OtpVerification activeOtpRecord(int attempts, int maxAttempts) {
        return OtpVerification.builder()
                .employeeId(employee.getId())
                .identifier("admin@example.test")
                .otpHash("stored-otp-hash")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .attempts(attempts)
                .maxAttempts(maxAttempts)
                .verified(false)
                .used(false)
                .build();
    }

    private String sha256(String value) throws NoSuchAlgorithmException {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    private LoginRequest loginRequest() {
        return LoginRequest.builder()
                .identifier("admin@example.test")
                .password("test-password")
                .build();
    }

    private void stubActiveHospital() {
        stubHospitalAssociation();
        when(keycloakClientService.login("admin@example.test", "test-password"))
                .thenReturn(Map.of("access_token", "mocked-access-token", "expires_in", 600));
    }

    private void stubEmployeeFound() {
        when(employeeRepository.findByEmailOrPhone("admin@example.test", "admin@example.test"))
                .thenReturn(Optional.of(employee));
    }

    private void assertLoggedStage(String stage) {
        assertTrue(logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("stage=" + stage)));
        assertTrue(logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .noneMatch(message -> message.contains("admin@example.test")
                        || message.contains("test-password")
                        || message.contains("mocked-access-token")
                        || message.contains("keycloak-user-17")));
    }

    private void stubHospitalAssociation() {
        when(hospitalAdminRepository.findByEmployeeId(17L))
                .thenReturn(Optional.of(HospitalAdmin.builder().hospitalId(42L).employeeId(17L).build()));
        when(hospitalRepository.findById(42L)).thenReturn(Optional.of(hospital));
    }

    private void stubValidKeycloakLogin() {
        when(jwtDecoder.decode("mocked-access-token")).thenReturn(jwtWithRealmRoles("HOSPITAL_ADMIN"));
    }

    private Jwt jwtWithRealmRoles(String... roles) {
        return Jwt.withTokenValue("mocked-access-token")
                .header("alg", "RS256")
                .subject("keycloak-user-17")
                .claim("realm_access", Map.of("roles", List.of(roles)))
                .build();
    }
}