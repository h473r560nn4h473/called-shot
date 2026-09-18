CREATE TABLE review (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    restaurant_id BIGINT        NOT NULL,
    user_id       BIGINT        NOT NULL,
    rating        INT           NOT NULL,
    content       VARCHAR(2000) NOT NULL,
    visit_date    DATE          NOT NULL,
    status        VARCHAR(10)   NOT NULL,
    hidden        BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at    DATETIME(6)   NULL,
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_review_restaurant (restaurant_id, id),
    INDEX idx_review_user (user_id, id),
    CONSTRAINT fk_review_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurant (id),
    CONSTRAINT fk_review_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 리뷰에서 먹었다고 고른 메뉴(여러 개).
CREATE TABLE review_menu (
    review_id BIGINT NOT NULL,
    menu_id   BIGINT NOT NULL,
    PRIMARY KEY (review_id, menu_id),
    INDEX idx_review_menu_menu (menu_id),
    CONSTRAINT fk_review_menu_review FOREIGN KEY (review_id) REFERENCES review (id),
    CONSTRAINT fk_review_menu_menu FOREIGN KEY (menu_id) REFERENCES menu (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
