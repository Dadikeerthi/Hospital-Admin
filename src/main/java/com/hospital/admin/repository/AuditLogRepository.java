package com.hospital.admin.repository;

import com.hospital.admin.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    // No custom methods needed – CRUD provided by JpaRepository
}
