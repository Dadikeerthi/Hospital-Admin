CREATE TABLE IF NOT EXISTS roles (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(100) NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL,
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    UNIQUE KEY uq_roles_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS permissions (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(100) NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL,
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    UNIQUE KEY uq_permissions_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS role_permissions (
    role_id       BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @employee_id_column_type = (
    SELECT COLUMN_TYPE
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'employee'
      AND column_name = 'id'
);

SET @create_employee_roles_sql = CONCAT(
    'CREATE TABLE IF NOT EXISTS employee_roles (',
    'employee_id ', @employee_id_column_type, ' NOT NULL, ',
    'role_id BIGINT NOT NULL, ',
    'assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, ',
    'PRIMARY KEY (employee_id, role_id), ',
    'KEY idx_employee_roles_role (role_id), ',
    'CONSTRAINT fk_employee_roles_employee FOREIGN KEY (employee_id) REFERENCES employee(id) ON DELETE CASCADE, ',
    'CONSTRAINT fk_employee_roles_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE',
    ') ENGINE=InnoDB DEFAULT CHARSET=utf8mb4'
);
PREPARE create_employee_roles_statement FROM @create_employee_roles_sql;
EXECUTE create_employee_roles_statement;
DEALLOCATE PREPARE create_employee_roles_statement;

INSERT IGNORE INTO roles (code, name, description, enabled) VALUES
    ('HOSPITAL_ADMIN', 'Hospital Admin', 'Manages one hospital and its linked operational workflows', TRUE),
    ('PLATFORM_ADMIN', 'Platform Admin', 'Reviews platform-level doctor approval requests', TRUE);

INSERT IGNORE INTO permissions (code, name, description, enabled) VALUES
    ('HOSPITAL_DASHBOARD_READ', 'View hospital dashboard', 'View the authorized hospital dashboard and master details', TRUE),
    ('HOSPITAL_LICENSE_RENEW', 'Renew hospital license', 'Submit a hospital license renewal', TRUE),
    ('DOCTOR_MANAGE', 'Manage hospital doctors', 'Add, link, list and edit doctors associated with a hospital', TRUE),
    ('CONSULTATION_READ', 'View consultations', 'Read hospital-scoped consultation records', TRUE),
    ('PRESCRIPTION_READ', 'View prescriptions', 'Read prescription records associated with visible consultations', TRUE),
    ('BLOCK_DATE_MANAGE', 'Manage doctor block dates', 'Create, view and remove hospital-scoped doctor block dates', TRUE),
    ('DOCTOR_APPROVAL_MANAGE', 'Review doctor approvals', 'Approve or reject pending doctor profiles', TRUE);

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE (r.code = 'HOSPITAL_ADMIN' AND p.code IN (
           'HOSPITAL_DASHBOARD_READ',
           'HOSPITAL_LICENSE_RENEW',
           'DOCTOR_MANAGE',
           'CONSULTATION_READ',
           'PRESCRIPTION_READ',
           'BLOCK_DATE_MANAGE'))
   OR (r.code = 'PLATFORM_ADMIN' AND p.code = 'DOCTOR_APPROVAL_MANAGE');

INSERT IGNORE INTO employee_roles (employee_id, role_id)
SELECT e.id, r.id
FROM employee e
JOIN roles r ON r.code COLLATE utf8mb4_unicode_ci = UPPER(e.role) COLLATE utf8mb4_unicode_ci;