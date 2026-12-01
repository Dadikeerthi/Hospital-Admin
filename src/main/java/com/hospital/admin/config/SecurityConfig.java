package com.hospital.admin.config;

import com.hospital.admin.entity.Permission;
import com.hospital.admin.entity.Role;
import com.hospital.admin.enums.PermissionCodes;
import com.hospital.admin.enums.RoleCodes;
import com.hospital.admin.repository.RoleRepository;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Configuration
public class SecurityConfig {

    private final RoleRepository roleRepository;

    public SecurityConfig(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(realmRoleAuthorities());
        return converter;
    }

    private Converter<Jwt, Collection<GrantedAuthority>> realmRoleAuthorities() {
        return jwt -> {
            List<GrantedAuthority> authorities = new ArrayList<>();
            Object realmAccessClaim = jwt.getClaims().get("realm_access");
            if (realmAccessClaim instanceof Map<?, ?> realmAccess) {
                Object rolesClaim = realmAccess.get("roles");
                if (rolesClaim instanceof Collection<?> roles) {
                    Set<String> roleCodes = roles.stream()
                            .filter(String.class::isInstance)
                            .map(String.class::cast)
                            .collect(java.util.stream.Collectors.toSet());
                    roleCodes.stream()
                            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                            .forEach(authorities::add);

                    if (!roleCodes.isEmpty()) {
                        roleRepository.findAllByCodeInAndEnabledTrue(roleCodes).stream()
                                .filter(Role::isEnabled)
                                .flatMap(role -> role.getPermissions().stream())
                                .filter(Permission::isEnabled)
                                .map(Permission::getCode)
                                .filter(code -> code != null && !code.isBlank())
                                .distinct()
                                .map(code -> new SimpleGrantedAuthority("PERMISSION_" + code))
                                .forEach(authorities::add);
                    }
                }
            }
            return authorities;
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * LOCAL profile security configuration.
     * Validates Bearer tokens issued by Keycloak via Spring OAuth2 Resource Server.
     */
    @Bean
    @Profile("local")
    @Order(1)
    public SecurityFilterChain localSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/hospital-admin/health").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/api/v1/hospital-admin/auth/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/hospital-admin/hospital-types/**").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/v1/hospital-admin/registrations",
                        "/api/v1/hospital-admin/registrations/**").permitAll()
                .requestMatchers("/api/v1/platform-admin/**")
                        .access(requireRoleAndPermission(RoleCodes.PLATFORM_ADMIN,
                                PermissionCodes.DOCTOR_APPROVAL_MANAGE))
                .requestMatchers("/api/v1/hospital-admin/hospitals/block-dates/**")
                        .access(requirePermission(PermissionCodes.BLOCK_DATE_MANAGE))
                .requestMatchers("/api/v1/hospital-admin/hospitals/consultations/*/prescriptions")
                        .access(requirePermission(PermissionCodes.PRESCRIPTION_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/consultations/*/prescriptions/**")
                        .access(requirePermission(PermissionCodes.PRESCRIPTION_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/consultations/**")
                        .access(requirePermission(PermissionCodes.CONSULTATION_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/license/renew")
                        .access(requirePermission(PermissionCodes.HOSPITAL_LICENSE_RENEW))
                .requestMatchers("/api/v1/hospital-admin/hospitals/doctors/**")
                        .access(requirePermission(PermissionCodes.DOCTOR_MANAGE))
                .requestMatchers("/api/v1/hospital-admin/hospitals/summary")
                        .access(requirePermission(PermissionCodes.HOSPITAL_DASHBOARD_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/**")
                        .access(requirePermission(PermissionCodes.HOSPITAL_DASHBOARD_READ))
                .anyRequest().access(requirePermission(PermissionCodes.HOSPITAL_DASHBOARD_READ))
            )
            .csrf(csrf -> csrf.disable())
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                    jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

        return http.build();
    }

    /**
     * Non-local profile security configuration.
     * Validates Keycloak JWTs on all protected endpoints.
     */
    @Bean
    @Profile("!local")
    @Order(2)
    public SecurityFilterChain productionSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/hospital-admin/health").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/api/v1/hospital-admin/auth/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/hospital-admin/hospital-types/**").permitAll()
                .requestMatchers("/api/v1/platform-admin/**")
                        .access(requireRoleAndPermission(RoleCodes.PLATFORM_ADMIN,
                                PermissionCodes.DOCTOR_APPROVAL_MANAGE))
                .requestMatchers("/api/v1/hospital-admin/hospitals/block-dates/**")
                        .access(requirePermission(PermissionCodes.BLOCK_DATE_MANAGE))
                .requestMatchers("/api/v1/hospital-admin/hospitals/consultations/*/prescriptions")
                        .access(requirePermission(PermissionCodes.PRESCRIPTION_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/consultations/*/prescriptions/**")
                        .access(requirePermission(PermissionCodes.PRESCRIPTION_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/consultations/**")
                        .access(requirePermission(PermissionCodes.CONSULTATION_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/license/renew")
                        .access(requirePermission(PermissionCodes.HOSPITAL_LICENSE_RENEW))
                .requestMatchers("/api/v1/hospital-admin/hospitals/doctors/**")
                        .access(requirePermission(PermissionCodes.DOCTOR_MANAGE))
                .requestMatchers("/api/v1/hospital-admin/hospitals/summary")
                        .access(requirePermission(PermissionCodes.HOSPITAL_DASHBOARD_READ))
                .requestMatchers("/api/v1/hospital-admin/hospitals/**")
                        .access(requirePermission(PermissionCodes.HOSPITAL_DASHBOARD_READ))
                .anyRequest().access(requirePermission(PermissionCodes.HOSPITAL_DASHBOARD_READ))
            )
            .csrf(csrf -> csrf.disable())
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                    jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

        return http.build();
    }

    AuthorizationManager<RequestAuthorizationContext> requireRoleAndPermission(
            String roleCode, String permissionCode) {
        return (authentication, context) -> {
            Authentication currentAuthentication = authentication.get();
            Collection<? extends GrantedAuthority> authorities = currentAuthentication.getAuthorities();
            boolean hasRole = authorities.contains(new SimpleGrantedAuthority("ROLE_" + roleCode));
            boolean hasPermission = authorities.contains(
                    new SimpleGrantedAuthority("PERMISSION_" + permissionCode));
            return new AuthorizationDecision(hasRole && hasPermission);
        };
    }

    AuthorizationManager<RequestAuthorizationContext> requirePermission(String permissionCode) {
        return (authentication, context) -> {
            Authentication currentAuthentication = authentication.get();
            boolean hasPermission = currentAuthentication.getAuthorities().contains(
                    new SimpleGrantedAuthority("PERMISSION_" + permissionCode));
            return new AuthorizationDecision(hasPermission);
        };
    }
}
