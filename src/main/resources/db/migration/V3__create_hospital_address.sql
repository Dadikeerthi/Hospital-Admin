-- V3: Hospital Address table
CREATE TABLE IF NOT EXISTS hospital_address (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    hospital_id BIGINT        NOT NULL,
    line1       VARCHAR(255)  NOT NULL,
    line2       VARCHAR(255),
    landmark    VARCHAR(255),
    city        VARCHAR(100)  NOT NULL,
    district    VARCHAR(100)  NOT NULL,
    state       VARCHAR(100)  NOT NULL,
    country     VARCHAR(100)  NOT NULL DEFAULT 'India',
    postal_code VARCHAR(20)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_address_hospital (hospital_id),
    CONSTRAINT fk_address_hospital FOREIGN KEY (hospital_id) REFERENCES hospital(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
