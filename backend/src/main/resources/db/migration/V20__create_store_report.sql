-- 회원의 가게 제보(새 가게·폐업·정보 수정). 관리자가 승인하면 restaurant 에 반영한다.
-- 폐업 제보의 증거 사진은 image(purpose = STORE_EVIDENCE 이며 target_id = 제보 id)에 둔다.
CREATE TABLE store_report (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL,
    type          VARCHAR(10)  NOT NULL,
    restaurant_id BIGINT       NULL,
    name          VARCHAR(100) NULL,
    food_group    VARCHAR(20)  NULL,
    address       VARCHAR(200) NULL,
    lat           DECIMAL(10, 7) NULL,
    lng           DECIMAL(10, 7) NULL,
    description   VARCHAR(500) NULL,
    status        VARCHAR(10)  NOT NULL,
    reject_reason VARCHAR(200) NULL,
    reviewed_by   BIGINT       NULL,
    reviewed_at   DATETIME(6)  NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_store_report_user (user_id, id),
    INDEX idx_store_report_status (status, id),
    INDEX idx_store_report_restaurant (restaurant_id, status),
    CONSTRAINT fk_store_report_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_store_report_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurant (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
