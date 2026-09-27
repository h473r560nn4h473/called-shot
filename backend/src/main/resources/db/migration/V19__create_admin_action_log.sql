-- 관리자 조치 이력. 대상은 종류+id 로 가리킨다(종류마다 테이블이 달라 외래키는 없다).
CREATE TABLE admin_action_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    admin_id    BIGINT       NOT NULL,
    action      VARCHAR(30)  NOT NULL,
    target_type VARCHAR(20)  NOT NULL,
    target_id   BIGINT       NOT NULL,
    memo        VARCHAR(500) NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_admin_action_log_action (action, id),
    INDEX idx_admin_action_log_target (target_type, target_id, id),
    INDEX idx_admin_action_log_admin (admin_id, id),
    CONSTRAINT fk_admin_action_log_admin FOREIGN KEY (admin_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
