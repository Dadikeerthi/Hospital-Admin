package com.hospital.admin.security;

import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalLicenseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LicenseExpiryInterceptorTest {

    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private HospitalLicenseRepository licenseRepository;

    @InjectMocks
    private LicenseExpiryInterceptor interceptor;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsUnmappedSubjectWithoutFallingBackToEmail() {
        setAuthentication("missing-subject", "admin@example.test");
        when(employeeRepository.findByKeycloakUserId("missing-subject")).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () -> preHandle());
        verify(employeeRepository, never()).findByEmail("admin@example.test");
        verify(licenseRepository, never()).findByHospitalIdAndIsCurrentTrue(5L);
    }

    @Test
    void rejectsEmployeeThatIsNotAHospitalAdmin() {
        setAuthentication("doctor-subject", null);
        when(employeeRepository.findByKeycloakUserId("doctor-subject")).thenReturn(Optional.of(Employee.builder()
                .role("DOCTOR")
                .hospital(Hospital.builder().id(5L).build())
                .build()));

        assertThrows(AccessDeniedException.class, () -> preHandle());
        verify(licenseRepository, never()).findByHospitalIdAndIsCurrentTrue(5L);
    }

    private boolean preHandle() throws Exception {
        return interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), new Object());
    }

    private void setAuthentication(String subject, String email) {
        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("sub", subject);
        if (email != null) {
            builder.claim("email", email);
        }
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(builder.build());
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}