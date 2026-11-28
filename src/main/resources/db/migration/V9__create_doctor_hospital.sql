-- V9: Doctor-Hospital association mapping
-- doctor_id is an external reference to the Doctor microservice; no FK enforced here.
CREATE TABLE IF NOT EXISTS doctor_hospital (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    hospital_id        BIGINT      NOT NULL,
    doctor_id          BIGINT      NOT NULL,
    association_status VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    linked_at          DATETIME,
    PRIMARY KEY (id),
    UNIQUE KEY uq_doctor_hospital (doctor_id, hospital_id),
    CONSTRAINT fk_dh_hospital FOREIGN KEY (hospital_id) REFERENCES hospital(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
