CREATE TABLE doctor_profile (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    registration_id    VARCHAR(100) NOT NULL,
    doctor_name        VARCHAR(255) NOT NULL,
    specialisation     VARCHAR(150) NOT NULL,
    phone              VARCHAR(20)  NOT NULL,
    email              VARCHAR(255) NOT NULL,
    external_doctor_id BIGINT       NULL,
    approval_status    VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_doctor_profile_registration_id (registration_id),
    UNIQUE KEY uq_doctor_profile_external_id (external_doctor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE doctor_hospital
    MODIFY COLUMN doctor_id BIGINT NULL,
    ADD COLUMN doctor_profile_id BIGINT NULL AFTER doctor_id,
    ADD UNIQUE KEY uq_hospital_doctor_profile (hospital_id, doctor_profile_id),
    ADD CONSTRAINT fk_doctor_hospital_profile
        FOREIGN KEY (doctor_profile_id) REFERENCES doctor_profile(id);

UPDATE doctor_hospital
SET doctor_id = NULL
WHERE doctor_id = 0 AND association_status = 'PENDING';