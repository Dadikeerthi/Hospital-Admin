ALTER TABLE doctor_profile
    ADD COLUMN reviewed_at DATETIME NULL,
    ADD COLUMN reviewed_by VARCHAR(255) NULL,
    ADD COLUMN rejection_reason VARCHAR(500) NULL;