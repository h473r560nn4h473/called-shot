-- 사이트 내 알림. 문구는 저장하지 않고 보여 줄 때 종류·행위자로 만든다(닉네임이 바뀌어도 지금 이름으로 보인다).
CREATE TABLE notification (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT      NOT NULL,
    type         VARCHAR(30) NOT NULL,
    target_type  VARCHAR(20) NOT NULL,
    target_id    BIGINT      NOT NULL,
    actor_id     BIGINT      NULL,
    read_at      DATETIME(6) NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_notification_recipient (recipient_id, id),
    INDEX idx_notification_unread (recipient_id, read_at),
    INDEX idx_notification_created (created_at),
    CONSTRAINT fk_notification_recipient FOREIGN KEY (recipient_id) REFERENCES users (id),
    CONSTRAINT fk_notification_actor FOREIGN KEY (actor_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
