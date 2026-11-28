package com.hospital.admin.repository;

import com.hospital.admin.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    boolean existsByEmployeeCode(String employeeCode);
    boolean existsByPhone(String phone);
    boolean existsByEmail(String email);

    Optional<Employee> findByEmailOrPhone(String email, String phone);
    Optional<Employee> findByEmail(String email);
    Optional<Employee> findByPhone(String phone);
    Optional<Employee> findByKeycloakUserId(String keycloakUserId);
}
