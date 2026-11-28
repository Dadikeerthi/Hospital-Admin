package com.hospital.admin.security;

import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.HospitalLicense;
import com.hospital.admin.exception.LicenseExpiredException;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalLicenseRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDate;
import java.util.Optional;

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
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return true;
        }

        // Resolve the authenticated employee from Keycloak sub or email claim
        Optional<Employee> employeeOpt = resolveEmployee(jwt);
        if (employeeOpt.isEmpty()) {
            // Platform administrators without a hospital Employee record are not blocked
            return true;
        }

        Long hospitalId = employeeOpt.get().getHospital().getId();
        HospitalLicense currentLicense = licenseRepository.findByHospitalIdAndIsCurrentTrue(hospitalId)
                .orElse(null);

        if (currentLicense != null && currentLicense.getValidTo().isBefore(LocalDate.now())) {
            throw new LicenseExpiredException(
                    "Hospital license has expired. Please renew your license to continue.");
        }

        return true;
    }

    private Optional<Employee> resolveEmployee(Jwt jwt) {
        String sub = jwt.getSubject();
        if (sub != null) {
            Optional<Employee> bySub = employeeRepository.findByKeycloakUserId(sub);
            if (bySub.isPresent()) {
                return bySub;
            }
        }
        String email = jwt.getClaimAsString("email");
        if (email == null) {
            email = jwt.getClaimAsString("preferred_username");
        }
        if (email != null) {
            return employeeRepository.findByEmail(email);
        }
        return Optional.empty();
    }
}
