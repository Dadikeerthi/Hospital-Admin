-- V6: Hospital License table
-- current_license_hospital_id is a generated/virtual column used by a unique partial index
-- to enforce one current license per hospital.
CREATE TABLE IF NOT EXISTS hospital_license (
    id                           BIGINT       NOT NULL AUTO_INCREMENT,
    hospital_id                  BIGINT       NOT NULL,
    license_number               VARCHAR(50)  NOT NULL,
    is_current                   BOOLEAN      NOT NULL DEFAULT FALSE,
    valid_from                   DATE         NOT NULL,
    valid_to                     DATE         NOT NULL,
    document_path                VARCHAR(500) NOT NULL,
    current_license_hospital_id  BIGINT GENERATED ALWAYS AS (IF(is_current = TRUE, hospital_id, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_license_number (license_number),
    UNIQUE KEY uq_current_license_per_hospital (current_license_hospital_id),
    CONSTRAINT fk_license_hospital FOREIGN KEY (hospital_id) REFERENCES hospital(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
