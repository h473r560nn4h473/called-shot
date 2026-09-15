-- 같은 가게에 같은 이름(공백은 무시하고 대소문자는 utf8mb4_unicode_ci 비교라 무시) 메뉴가 둘 생기지 않게 한다.
-- 삭제된 메뉴는 키를 NULL 로 두어 같은 이름으로 다시 등록할 수 있다(NULL 은 UNIQUE 에서 서로 겹치지 않는다).
ALTER TABLE menu
    ADD COLUMN name_key VARCHAR(50) AS (IF(deleted_at IS NULL, REPLACE(name, ' ', ''), NULL)) PERSISTENT,
    ADD UNIQUE KEY uk_menu_restaurant_name_key (restaurant_id, name_key),
    ADD CONSTRAINT fk_menu_created_by FOREIGN KEY (created_by) REFERENCES users (id);

CREATE TABLE menu_submission (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    restaurant_id BIGINT       NOT NULL,
    user_id       BIGINT       NOT NULL,
    image_id      BIGINT       NULL,
    status        VARCHAR(10)  NOT NULL,
    reject_reason VARCHAR(200) NULL,
    reviewed_by   BIGINT       NULL,
    reviewed_at   DATETIME(6)  NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_menu_submission_restaurant (restaurant_id, status, reviewed_at),
    INDEX idx_menu_submission_user (user_id, id),
    INDEX idx_menu_submission_status (status, id),
    CONSTRAINT fk_menu_submission_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurant (id),
    CONSTRAINT fk_menu_submission_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_menu_submission_image FOREIGN KEY (image_id) REFERENCES image (id),
    CONSTRAINT fk_menu_submission_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE menu_submission_item (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    submission_id BIGINT      NOT NULL,
    name          VARCHAR(50) NOT NULL,
    price         INT         NULL,
    status        VARCHAR(10) NOT NULL,
    menu_id       BIGINT      NULL,
    sort_order    INT         NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_menu_submission_item_submission (submission_id, sort_order),
    CONSTRAINT fk_menu_submission_item_submission FOREIGN KEY (submission_id) REFERENCES menu_submission (id),
    CONSTRAINT fk_menu_submission_item_menu FOREIGN KEY (menu_id) REFERENCES menu (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
