-- V5: Hospital Statutory (optional billing/tax details)
CREATE TABLE IF NOT EXISTS hospital_statutory (
    hospital_id          BIGINT       NOT NULL,
    gstin                VARCHAR(15),
    pan                  VARCHAR(10),
    bank_account_holder  VARCHAR(100),
    bank_account_number  VARCHAR(30),
    ifsc                 VARCHAR(11),
    PRIMARY KEY (hospital_id),
    CONSTRAINT fk_statutory_hospital FOREIGN KEY (hospital_id) REFERENCES hospital(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
