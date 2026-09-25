-- 신고(리뷰·게시글·댓글·메뉴 공통). 같은 대상은 회원당 한 번만 신고할 수 있다.
CREATE TABLE report (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    target_type VARCHAR(10)  NOT NULL,
    target_id   BIGINT       NOT NULL,
    reporter_id BIGINT       NOT NULL,
    reason      VARCHAR(20)  NOT NULL,
    detail      VARCHAR(500) NULL,
    status      VARCHAR(10)  NOT NULL,
    handled_by  BIGINT       NULL,
    handled_at  DATETIME(6)  NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_report_target_reporter UNIQUE (target_type, target_id, reporter_id),
    INDEX idx_report_status_target (status, target_type, target_id),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES users (id),
    CONSTRAINT fk_report_handled_by FOREIGN KEY (handled_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
