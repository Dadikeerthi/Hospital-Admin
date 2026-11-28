-- V12: OTP verification table for forgot-password / reset-password flow
CREATE TABLE IF NOT EXISTS otp_verification (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id  BIGINT UNSIGNED NOT NULL,
    identifier   VARCHAR(255) NOT NULL,
    otp_hash     VARCHAR(255) NOT NULL,
    expires_at   DATETIME     NOT NULL,
    attempts     INT          NOT NULL DEFAULT 0,
    max_attempts INT          NOT NULL DEFAULT 5,
    verified     BOOLEAN      NOT NULL DEFAULT FALSE,
    used         BOOLEAN      NOT NULL DEFAULT FALSE,
    reset_token  VARCHAR(100),
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_otp_identifier (identifier),
    KEY idx_otp_reset_token (reset_token),
    CONSTRAINT fk_otp_employee FOREIGN KEY (employee_id) REFERENCES employee(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
