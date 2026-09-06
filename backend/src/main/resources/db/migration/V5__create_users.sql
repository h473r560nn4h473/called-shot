CREATE TABLE users (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    email           VARCHAR(100) NULL,
    password_hash   VARCHAR(100) NULL,
    nickname        VARCHAR(30)  NOT NULL,
    role            VARCHAR(10)  NOT NULL,
    status          VARCHAR(10)  NOT NULL,
    suspended_until DATETIME(6)  NULL,
    deleted_at      DATETIME(6)  NULL,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_nickname (nickname)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

ALTER TABLE pick_log
    ADD CONSTRAINT fk_pick_log_user FOREIGN KEY (user_id) REFERENCES users (id);
