ALTER TABLE doctor_hospital
    MODIFY COLUMN id BIGINT NOT NULL AUTO_INCREMENT,
    MODIFY COLUMN doctor_id BIGINT NULL;

SET @doctor_hospital_index_exists = (
    SELECT COUNT(*)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'doctor_hospital'
      AND index_name = 'uq_doctor_hospital_id_doctor'
);
SET @doctor_hospital_index_sql = IF(
    @doctor_hospital_index_exists = 0,
    'ALTER TABLE doctor_hospital ADD UNIQUE KEY uq_doctor_hospital_id_doctor (id, doctor_id)',
    'SELECT 1'
);
PREPARE doctor_hospital_index_statement FROM @doctor_hospital_index_sql;
EXECUTE doctor_hospital_index_statement;
DEALLOCATE PREPARE doctor_hospital_index_statement;

CREATE TABLE hospital_appointments (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    doctor_hospital_id       BIGINT       NOT NULL,
    source_doctor_id         BIGINT       NOT NULL,
    source_appointment_id    BIGINT       NULL,
    user_id                  BIGINT       NOT NULL,
    family_member_id         BIGINT       NULL,
    patient_name             VARCHAR(255) NOT NULL,
    appointment_date         DATE         NOT NULL,
    appointment_time         TIME         NULL,
    consultation_mode        VARCHAR(20)  NULL,
    patient_notes             TEXT         NULL,
    status                    VARCHAR(30)  NOT NULL,
    appointment_type          VARCHAR(30)  NULL,
    demo_key                  VARCHAR(64)  NULL,
    created_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_hospital_appointment_id_user (id, user_id),
    UNIQUE KEY uq_hospital_appointment_source (doctor_hospital_id, source_appointment_id),
    UNIQUE KEY uq_hospital_appointment_demo_key (demo_key),
    KEY idx_hospital_appointment_date (doctor_hospital_id, appointment_date),
    CONSTRAINT fk_hospital_appointment_doctor_hospital
        FOREIGN KEY (doctor_hospital_id, source_doctor_id) REFERENCES doctor_hospital(id, doctor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE hospital_prescriptions (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    appointment_id           BIGINT       NOT NULL,
    source_medical_record_id BIGINT       NULL,
    user_id                  BIGINT       NOT NULL,
    family_member_id         BIGINT       NULL,
    member_name              VARCHAR(100) NULL,
    report_name              VARCHAR(255) NOT NULL,
    hospital_name            VARCHAR(255) NULL,
    record_type_id           BIGINT       NOT NULL,
    category_id               BIGINT       NULL,
    doctor_name               VARCHAR(255) NULL,
    test_date                 DATE         NOT NULL,
    dosage                    VARCHAR(100) NULL,
    duration                  VARCHAR(100) NULL,
    duration_days             INT          NULL,
    notes                     TEXT         NULL,
    summary                   TEXT         NULL,
    tags                      VARCHAR(500) NULL,
    status                    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    deleted_at                DATETIME     NULL,
    created_by                BIGINT       NULL,
    updated_by                BIGINT       NULL,
    demo_key                  VARCHAR(64)  NULL,
    created_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_hospital_prescription_source (source_medical_record_id),
    UNIQUE KEY uq_hospital_prescription_demo_key (demo_key),
    KEY idx_hospital_prescription_appointment (appointment_id, created_at),
    CONSTRAINT fk_hospital_prescription_appointment_user
        FOREIGN KEY (appointment_id, user_id) REFERENCES hospital_appointments(id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE hospital_prescription_medicines (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    prescription_id      BIGINT       NOT NULL,
    medicine_name        VARCHAR(255) NOT NULL,
    frequency            VARCHAR(100) NOT NULL,
    dosage               VARCHAR(100) NULL,
    duration_days        INT          NULL,
    medication_form      VARCHAR(50)  NULL,
    sequence             INT          NOT NULL,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           DATETIME     NULL,
    PRIMARY KEY (id),
    KEY idx_hospital_prescription_medicine (prescription_id, sequence),
    CONSTRAINT fk_hospital_prescription_medicine
        FOREIGN KEY (prescription_id) REFERENCES hospital_prescriptions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE hospital_prescription_files (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    prescription_id      BIGINT       NOT NULL,
    file_name            VARCHAR(255) NOT NULL,
    file_type            VARCHAR(50)  NOT NULL,
    file_size            BIGINT       NOT NULL,
    file_path            VARCHAR(500) NOT NULL,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           DATETIME     NULL,
    PRIMARY KEY (id),
    KEY idx_hospital_prescription_file (prescription_id),
    CONSTRAINT fk_hospital_prescription_file
        FOREIGN KEY (prescription_id) REFERENCES hospital_prescriptions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;