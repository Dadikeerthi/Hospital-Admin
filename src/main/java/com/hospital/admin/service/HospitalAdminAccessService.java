package com.hospital.admin.service;

import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.HospitalAdmin;
import com.hospital.admin.enums.RoleCodes;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalAdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HospitalAdminAccessService {

    private final EmployeeRepository employeeRepository;
    private final HospitalAdminRepository hospitalAdminRepository;

    public Long requireCurrentHospitalId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AccessDeniedException("Hospital Admin authentication is required");
        }

        Jwt jwt = jwtAuthentication.getToken();
        if (jwt.getSubject() == null) {
            throw new AccessDeniedException("Hospital Admin authentication is required");
        }

        Employee employee = employeeRepository.findByKeycloakUserId(jwt.getSubject())
                .orElseThrow(() -> new AccessDeniedException("Hospital Admin account is not mapped"));
        if (!employee.hasAnyEnabledRole()
                || !employee.hasAnyPermission()
                || employee.getHospital() == null) {
            throw new AccessDeniedException("Hospital account is not authorized");
        }

        Long employeeHospitalId = employee.getHospital().getId();
        if (employee.hasRole(RoleCodes.HOSPITAL_ADMIN)) {
            HospitalAdmin hospitalAdmin = hospitalAdminRepository.findByEmployeeId(employee.getId())
                    .orElseThrow(() -> new AccessDeniedException("Hospital Admin hospital mapping is missing"));
            if (hospitalAdmin.getHospitalId() == null || !hospitalAdmin.getHospitalId().equals(employeeHospitalId)) {
                throw new AccessDeniedException("Hospital Admin hospital mapping is inconsistent");
            }
        }
        return employeeHospitalId;
    }

    public void verifyHospitalOwnership(Long requestedHospitalId) {
        Long currentHospitalId = requireCurrentHospitalId();
        if (requestedHospitalId == null || !currentHospitalId.equals(requestedHospitalId)) {
            throw new AccessDeniedException("Access denied for this hospital");
        }
    }
}