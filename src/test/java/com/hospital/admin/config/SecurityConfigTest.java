package com.hospital.admin.config;

import com.hospital.admin.entity.Permission;
import com.hospital.admin.entity.Role;
import com.hospital.admin.enums.PermissionCodes;
import com.hospital.admin.enums.RoleCodes;
import com.hospital.admin.repository.RoleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityConfigTest {

    private final RoleRepository roleRepository = mock(RoleRepository.class);
    private final SecurityConfig securityConfig = new SecurityConfig(roleRepository);

    @Test
    void mapsHospitalAdminRealmRoleToSpringRoleAuthority() {
        Jwt jwt = jwtWithRoles(List.of("HOSPITAL_ADMIN"));

        AbstractAuthenticationToken authentication = securityConfig.jwtAuthenticationConverter().convert(jwt);

        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_HOSPITAL_ADMIN".equals(authority.getAuthority())));
    }

    @Test
    void doesNotGrantHospitalAdminAuthorityWhenRealmRoleIsAbsent() {
        Jwt jwt = jwtWithRoles(List.of("DOCTOR"));

        AbstractAuthenticationToken authentication = securityConfig.jwtAuthenticationConverter().convert(jwt);

        assertFalse(authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_HOSPITAL_ADMIN".equals(authority.getAuthority())));
    }

    @Test
    void mapsPlatformAdminRoleWithoutGrantingHospitalAdminRole() {
        Jwt jwt = jwtWithRoles(List.of("PLATFORM_ADMIN"));

        AbstractAuthenticationToken authentication = securityConfig.jwtAuthenticationConverter().convert(jwt);

        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_PLATFORM_ADMIN".equals(authority.getAuthority())));
        assertFalse(authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_HOSPITAL_ADMIN".equals(authority.getAuthority())));
    }

    @Test
    void mapsEnabledRolePermissionsFromDatabaseToAuthorities() {
        Role hospitalAdmin = Role.builder()
                .code("HOSPITAL_ADMIN")
                .enabled(true)
                .permissions(Set.of(Permission.builder()
                        .code("DOCTOR_MANAGE")
                        .enabled(true)
                        .build()))
                .build();
        when(roleRepository.findAllByCodeInAndEnabledTrue(Set.of("HOSPITAL_ADMIN")))
                .thenReturn(List.of(hospitalAdmin));

        AbstractAuthenticationToken authentication = securityConfig.jwtAuthenticationConverter()
                .convert(jwtWithRoles(List.of("HOSPITAL_ADMIN")));

        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> "PERMISSION_DOCTOR_MANAGE".equals(authority.getAuthority())));
    }

    @Test
    void doesNotGrantDatabasePermissionWhenRoleHasNoPermissionMapping() {
        when(roleRepository.findAllByCodeInAndEnabledTrue(Set.of("HOSPITAL_ADMIN"))).thenReturn(List.of());

        AbstractAuthenticationToken authentication = securityConfig.jwtAuthenticationConverter()
                .convert(jwtWithRoles(List.of("HOSPITAL_ADMIN")));

        assertFalse(authentication.getAuthorities().stream()
                .anyMatch(authority -> "PERMISSION_DOCTOR_MANAGE".equals(authority.getAuthority())));
    }

    @Test
    void requiresBothRealmRoleAndDatabasePermissionForProtectedOperation() {
        var manager = securityConfig.requireRoleAndPermission(
                RoleCodes.HOSPITAL_ADMIN, PermissionCodes.DOCTOR_MANAGE);
        var requestContext = new RequestAuthorizationContext(new MockHttpServletRequest());
        var roleOnly = new UsernamePasswordAuthenticationToken("employee", "",
                List.of(new SimpleGrantedAuthority("ROLE_HOSPITAL_ADMIN")));
        var roleAndPermission = new UsernamePasswordAuthenticationToken("employee", "",
                List.of(new SimpleGrantedAuthority("ROLE_HOSPITAL_ADMIN"),
                        new SimpleGrantedAuthority("PERMISSION_DOCTOR_MANAGE")));

        AuthorizationDecision denied = manager.check(() -> roleOnly, requestContext);
        AuthorizationDecision allowed = manager.check(() -> roleAndPermission, requestContext);

        assertFalse(denied.isGranted());
        assertTrue(allowed.isGranted());
    }

    @Test
    void grantsHospitalEndpointByPermissionWithoutHardcodedRoleName() {
        var manager = securityConfig.requirePermission(PermissionCodes.CONSULTATION_READ);
        var requestContext = new RequestAuthorizationContext(new MockHttpServletRequest());
        var diagnosticRole = new UsernamePasswordAuthenticationToken("employee", "",
                List.of(new SimpleGrantedAuthority("ROLE_DIAGNOSTIC_ADMIN"),
                        new SimpleGrantedAuthority("PERMISSION_CONSULTATION_READ")));

        AuthorizationDecision decision = manager.check(() -> diagnosticRole, requestContext);

        assertTrue(decision.isGranted());
    }

    private Jwt jwtWithRoles(List<String> roles) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("sub", "subject-1")
                .claim("realm_access", Map.of("roles", roles))
                .build();
    }
}