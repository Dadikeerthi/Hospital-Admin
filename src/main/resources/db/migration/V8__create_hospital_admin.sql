-- V8: Hospital Admin mapping (one admin per hospital at launch)
CREATE TABLE IF NOT EXISTS hospital_admin (
    hospital_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    PRIMARY KEY (hospital_id),
    UNIQUE KEY uq_hospital_admin_employee (employee_id),
    CONSTRAINT fk_ha_hospital  FOREIGN KEY (hospital_id) REFERENCES hospital(id),
    CONSTRAINT fk_ha_employee  FOREIGN KEY (employee_id) REFERENCES employee(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
