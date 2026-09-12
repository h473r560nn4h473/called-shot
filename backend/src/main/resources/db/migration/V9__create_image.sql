CREATE TABLE image (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    uploader_id  BIGINT       NOT NULL,
    purpose      VARCHAR(20)  NOT NULL,
    target_id    BIGINT       NULL,
    stored_path  VARCHAR(255) NOT NULL,
    content_type VARCHAR(30)  NOT NULL,
    size_bytes   INT          NOT NULL,
    width        INT          NOT NULL,
    height       INT          NOT NULL,
    sort_order   INT          NULL,
    created_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_image_stored_path (stored_path),
    INDEX idx_image_purpose_target (purpose, target_id),
    CONSTRAINT fk_image_uploader FOREIGN KEY (uploader_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

ALTER TABLE users
    ADD COLUMN profile_image_id BIGINT NULL AFTER nickname,
    ADD CONSTRAINT fk_users_profile_image FOREIGN KEY (profile_image_id) REFERENCES image (id);
