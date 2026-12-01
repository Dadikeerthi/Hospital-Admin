ALTER TABLE doctor_hospital
    MODIFY COLUMN association_status VARCHAR(10) NOT NULL DEFAULT 'PENDING';