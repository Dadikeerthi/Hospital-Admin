CREATE TABLE hospital_doctor_blocked_dates (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    doctor_hospital_id BIGINT       NOT NULL,
    start_date         DATE         NOT NULL,
    end_date           DATE         NOT NULL,
    reason             VARCHAR(100) NOT NULL,
    note               VARCHAR(500) NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_hospital_doctor_blocked_dates_range (doctor_hospital_id, start_date, end_date),
    CONSTRAINT fk_hospital_doctor_blocked_dates_association
        FOREIGN KEY (doctor_hospital_id) REFERENCES doctor_hospital(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;