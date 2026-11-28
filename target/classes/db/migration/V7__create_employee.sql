-- V7: Employee table (hospital staff, initially hospital admin role)
CREATE TABLE IF NOT EXISTS employee (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    hospital_id      BIGINT        NOT NULL,
    employee_code    VARCHAR(50)   NOT NULL,
    name             VARCHAR(255)  NOT NULL,
    phone            VARCHAR(20)   NOT NULL,
    email            VARCHAR(255)  NOT NULL,
    designation      VARCHAR(100),
    role             VARCHAR(50)   NOT NULL DEFAULT 'HOSPITAL_ADMIN',
    keycloak_user_id VARCHAR(100),
    PRIMARY KEY (id),
    UNIQUE KEY uq_employee_code (employee_code),
    UNIQUE KEY uq_employee_phone (phone),
    UNIQUE KEY uq_employee_email (email),
    UNIQUE KEY uq_employee_keycloak_id (keycloak_user_id),
    CONSTRAINT fk_employee_hospital FOREIGN KEY (hospital_id) REFERENCES hospital(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
