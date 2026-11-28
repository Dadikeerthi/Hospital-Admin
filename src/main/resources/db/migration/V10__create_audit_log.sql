-- V10: Audit Log table
CREATE TABLE IF NOT EXISTS audit_log (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    entity       VARCHAR(100)  NOT NULL,
    entity_id    BIGINT        NOT NULL,
    action       VARCHAR(50)   NOT NULL,
    performed_at DATETIME,
    performed_by VARCHAR(100),
    details      TEXT,
    PRIMARY KEY (id),
    KEY idx_audit_entity (entity, entity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
