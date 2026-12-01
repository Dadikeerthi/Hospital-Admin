package com.hospital.admin.service;

import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.HospitalAdmin;
import com.hospital.admin.entity.Permission;
import com.hospital.admin.entity.Role;
import com.hospital.admin.enums.PermissionCodes;
import com.hospital.admin.enums.RoleCodes;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalAdminRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HospitalAdminAccessServiceTest {

    private static final Long HOSPITAL_ID = 5L;
    private static final Long EMPLOYEE_ID = 3L;
    private static final String SUBJECT = "subject-3";

    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private HospitalAdminRepository hospitalAdminRepository;
    @InjectMocks
    private HospitalAdminAccessService accessService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void resolvesHospitalFromAuthenticatedHospitalAdminMapping() {
        setAuthentication();
        when(employeeRepository.findByKeycloakUserId(SUBJECT)).thenReturn(Optional.of(Employee.builder()
                .id(EMPLOYEE_ID)
                .role(RoleCodes.HOSPITAL_ADMIN)
                .roles(Set.of(hospitalAdminRole()))
                .hospital(Hospital.builder().id(HOSPITAL_ID).build())
                .build()));
        when(hospitalAdminRepository.findByEmployeeId(EMPLOYEE_ID)).thenReturn(Optional.of(HospitalAdmin.builder()
                .employeeId(EMPLOYEE_ID)
                .hospitalId(HOSPITAL_ID)
                .build()));

        assertEquals(HOSPITAL_ID, accessService.requireCurrentHospitalId());
    }

    @Test
    void resolvesHospitalForFutureRoleUsingItsPermissionsWithoutAdminMapping() {
        setAuthentication();
        when(employeeRepository.findByKeycloakUserId(SUBJECT)).thenReturn(Optional.of(Employee.builder()
                .id(EMPLOYEE_ID)
                .role("DIAGNOSTIC_ADMIN")
                .roles(Set.of(Role.builder()
                        .code("DIAGNOSTIC_ADMIN")
                        .enabled(true)
                        .permissions(Set.of(Permission.builder()
                                .code(PermissionCodes.CONSULTATION_READ)
                                .enabled(true)
                                .build()))
                        .build()))
                .hospital(Hospital.builder().id(HOSPITAL_ID).build())
                .build()));

        assertEquals(HOSPITAL_ID, accessService.requireCurrentHospitalId());
        verify(hospitalAdminRepository, never()).findByEmployeeId(EMPLOYEE_ID);
    }

    @Test
    void deniesNonHospitalAdminRole() {
        setAuthentication();
        when(employeeRepository.findByKeycloakUserId(SUBJECT)).thenReturn(Optional.of(Employee.builder()
                .id(EMPLOYEE_ID)
                .role("DOCTOR")
                .hospital(Hospital.builder().id(HOSPITAL_ID).build())
                .build()));

        assertThrows(AccessDeniedException.class, accessService::requireCurrentHospitalId);
        verify(hospitalAdminRepository, never()).findByEmployeeId(EMPLOYEE_ID);
    }

    @Test
    void deniesInconsistentEmployeeAndHospitalAdminMappings() {
        setAuthentication();
        when(employeeRepository.findByKeycloakUserId(SUBJECT)).thenReturn(Optional.of(Employee.builder()
                .id(EMPLOYEE_ID)
                .role(RoleCodes.HOSPITAL_ADMIN)
                .roles(Set.of(hospitalAdminRole()))
                .hospital(Hospital.builder().id(HOSPITAL_ID).build())
                .build()));
        when(hospitalAdminRepository.findByEmployeeId(EMPLOYEE_ID)).thenReturn(Optional.of(HospitalAdmin.builder()
                .employeeId(EMPLOYEE_ID)
                .hospitalId(6L)
                .build()));

        assertThrows(AccessDeniedException.class, accessService::requireCurrentHospitalId);
    }

    @Test
    void deniesWhenJwtAuthenticationIsMissing() {
        assertThrows(AccessDeniedException.class, accessService::requireCurrentHospitalId);
    }

    private void setAuthentication() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(SUBJECT)
                .build();
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt);
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private Role hospitalAdminRole() {
        return Role.builder()
                .code(RoleCodes.HOSPITAL_ADMIN)
                .enabled(true)
                .permissions(Set.of(Permission.builder()
                        .code(PermissionCodes.HOSPITAL_DASHBOARD_READ)
                        .enabled(true)
                        .build()))
                .build();
    }
}