package com.hospital.admin.security;

import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.HospitalLicense;
import com.hospital.admin.exception.LicenseExpiredException;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalLicenseRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDate;

/**
 * Enforces automatic blocking when the authenticated Hospital Admin's hospital license
 * has expired ({@code validTo < today}).
 *
 * <p>Allows summary and license-renewal endpoints so the admin can view status and renew
 * the license, while blocking operational endpoints (doctors, consultations, prescriptions,
 * block dates) with HTTP 403 ({@code LICENSE_EXPIRED}).</p>
 */
@Component
@RequiredArgsConstructor
public class LicenseExpiryInterceptor implements HandlerInterceptor {

    private final EmployeeRepository employeeRepository;
    private final HospitalLicenseRepository licenseRepository;

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AccessDeniedException("Hospital Admin authentication is required");
        }

        String subject = jwtAuthentication.getToken().getSubject();
        if (subject == null) {
            throw new AccessDeniedException("Hospital Admin authentication is required");
        }
        Employee employee = employeeRepository.findByKeycloakUserId(subject)
                .orElseThrow(() -> new AccessDeniedException("Hospital Admin account is not mapped"));
        if (!employee.hasAnyEnabledRole()
                || !employee.hasAnyPermission()
                || employee.getHospital() == null) {
            throw new AccessDeniedException("Hospital account is not authorized");
        }

        Long hospitalId = employee.getHospital().getId();
        HospitalLicense currentLicense = licenseRepository.findByHospitalIdAndIsCurrentTrue(hospitalId)
                .orElse(null);

        if (currentLicense != null && currentLicense.getValidTo().isBefore(LocalDate.now())) {
            throw new LicenseExpiredException(
                    "Hospital license has expired. Please renew your license to continue.");
        }

        return true;
    }
}
