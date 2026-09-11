CREATE TABLE email_verification (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    email            VARCHAR(100) NOT NULL,
    purpose          VARCHAR(20)  NOT NULL,
    code_hash        CHAR(64)     NOT NULL,
    expires_at       DATETIME(6)  NOT NULL,
    attempt_count    INT          NOT NULL DEFAULT 0,
    verified_at      DATETIME(6)  NULL,
    token_hash       CHAR(64)     NULL,
    token_expires_at DATETIME(6)  NULL,
    used_at          DATETIME(6)  NULL,
    created_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_email_verification_token (token_hash),
    INDEX idx_email_verification_email_purpose (email, purpose)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
