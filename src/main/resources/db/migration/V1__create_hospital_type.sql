-- V1: Hospital Type master table
CREATE TABLE IF NOT EXISTS hospital_type (
    id   BIGINT       NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_hospital_type_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
