-- V2: Hospital master table
CREATE TABLE IF NOT EXISTS hospital (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    name                  VARCHAR(255)  NOT NULL,
    registration_number   VARCHAR(50)   NOT NULL,
    type_id               BIGINT        NOT NULL,
    operational_status    VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
    year_of_establishment DATE          NOT NULL,
    access_restriction    VARCHAR(20)   NOT NULL DEFAULT 'NONE',
    created_at            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_hospital_reg_number (registration_number),
    CONSTRAINT fk_hospital_type FOREIGN KEY (type_id) REFERENCES hospital_type(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
