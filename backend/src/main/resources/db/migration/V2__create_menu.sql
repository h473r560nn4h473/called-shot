CREATE TABLE menu (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    restaurant_id BIGINT      NOT NULL,
    name          VARCHAR(50) NOT NULL,
    price         INT         NULL,
    created_by    BIGINT      NULL,
    hidden        BOOLEAN     NOT NULL DEFAULT FALSE,
    deleted_at    DATETIME(6) NULL,
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_menu_restaurant_id (restaurant_id),
    CONSTRAINT fk_menu_restaurant FOREIGN KEY (restaurant_id) REFERENCES restaurant (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
