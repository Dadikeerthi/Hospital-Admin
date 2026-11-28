-- V4: Hospital Contact table
CREATE TABLE IF NOT EXISTS hospital_contact (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    hospital_id       BIGINT        NOT NULL,
    primary_phone     VARCHAR(20)   NOT NULL,
    secondary_phone   VARCHAR(20),
    email             VARCHAR(255)  NOT NULL,
    website           VARCHAR(255),
    emergency_contact VARCHAR(20),
    PRIMARY KEY (id),
    UNIQUE KEY uq_contact_primary_phone (primary_phone),
    UNIQUE KEY uq_contact_email (email),
    CONSTRAINT fk_contact_hospital FOREIGN KEY (hospital_id) REFERENCES hospital(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
