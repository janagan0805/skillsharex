-- Additive Migration v13: Server-Side Opaque Authentication Tokens (VULN-001 Phase 1)
-- Safe for existing data: does NOT alter or drop any existing table or record.
-- Apply ONLY to a dedicated staging/test database first after taking a verified backup.
--
-- Rollback (ONLY if reverting Phase 1 on staging):
--   DROP TABLE IF EXISTS user_tokens;

CREATE TABLE IF NOT EXISTS user_tokens (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id INT(11) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    client_type ENUM('android', 'web', 'other') NOT NULL DEFAULT 'other',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at DATETIME NULL DEFAULT NULL,
    expires_at DATETIME NOT NULL,
    revoked_at DATETIME NULL DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_user_tokens_hash (token_hash),
    KEY idx_user_tokens_user (user_id),
    KEY idx_user_tokens_expires (expires_at),
    CONSTRAINT fk_user_tokens_user
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
