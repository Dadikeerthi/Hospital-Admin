package com.hospital.admin.db;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RolePermissionMigrationTest {

    @Test
    void createsRoleAndPermissionMappingsAndBackfillsExistingEmployees() throws IOException {
        String migration;
        try (var input = new ClassPathResource(
                "db/migration/V21__create_role_permission_model.sql").getInputStream()) {
            migration = new String(input.readAllBytes(), StandardCharsets.UTF_8).toLowerCase();
        }

        assertTrue(migration.contains("create table if not exists roles"));
        assertTrue(migration.contains("create table if not exists permissions"));
        assertTrue(migration.contains("create table if not exists role_permissions"));
        assertTrue(migration.contains("create table if not exists employee_roles"));
        assertTrue(migration.contains("information_schema.columns"));
        assertTrue(migration.contains("column_type"));
        assertTrue(migration.contains("insert ignore into roles"));
        assertTrue(migration.contains("insert ignore into permissions"));
        assertTrue(migration.contains("insert ignore into role_permissions"));
        assertTrue(migration.contains("insert ignore into employee_roles"));
        assertTrue(migration.contains("'hospital_admin'"));
        assertTrue(migration.contains("'platform_admin'"));
        assertTrue(migration.contains("join roles r on r.code collate utf8mb4_unicode_ci = upper(e.role) collate utf8mb4_unicode_ci"));
        assertTrue(migration.contains("'block_date_manage'"));
        assertTrue(migration.contains("'doctor_approval_manage'"));
    }
}