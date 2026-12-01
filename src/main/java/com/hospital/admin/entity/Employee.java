package com.hospital.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.HashSet;
import java.util.Set;

/**
 * JPA entity for the {@code employee} table.
 */
@Entity
@Table(name = "employee")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Hospital hospital;

    @Column(name = "employee_code", length = 50, nullable = false, unique = true)
    private String employeeCode;

    @Column(name = "name", length = 255, nullable = false)
    private String name;

    @Column(name = "phone", length = 20, nullable = false, unique = true)
    private String phone;

    @Column(name = "email", length = 255, nullable = false, unique = true)
    private String email;

    @Column(name = "designation", length = 100)
    private String designation;

    @Column(name = "keycloak_user_id", length = 100, unique = true)
    private String keycloakUserId;

    @Column(name = "role", length = 50, nullable = false)
    private String role;

    @Builder.Default
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "employee_roles",
            joinColumns = @JoinColumn(name = "employee_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Set<Role> roles = new HashSet<>();

    public boolean hasRole(String roleCode) {
        return roles != null && roles.stream()
                .anyMatch(assignedRole -> assignedRole.isEnabled() && roleCode.equals(assignedRole.getCode()));
    }

    public boolean hasAnyEnabledRole() {
        return roles != null && roles.stream().anyMatch(Role::isEnabled);
    }

    public boolean hasPermission(String permissionCode) {
        return roles != null && roles.stream()
                .filter(Role::isEnabled)
                .filter(assignedRole -> assignedRole.getPermissions() != null)
                .flatMap(assignedRole -> assignedRole.getPermissions().stream())
                .anyMatch(permission -> permission.isEnabled() && permissionCode.equals(permission.getCode()));
    }

    public boolean hasAnyPermission() {
        return roles != null && roles.stream()
                .filter(Role::isEnabled)
                .filter(assignedRole -> assignedRole.getPermissions() != null)
                .flatMap(assignedRole -> assignedRole.getPermissions().stream())
                .anyMatch(Permission::isEnabled);
    }
}
