-- 게시글. 본문은 걸러 낸 HTML(content_html)과 검색용으로 태그를 뺀 글자(content_text)를 함께 둔다.
CREATE TABLE post (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    type          VARCHAR(10)  NOT NULL,
    pinned        BOOLEAN      NOT NULL DEFAULT FALSE,
    title         VARCHAR(100) NOT NULL,
    content_html  MEDIUMTEXT   NOT NULL,
    content_text  MEDIUMTEXT   NOT NULL,
    user_id       BIGINT       NOT NULL,
    view_count    INT          NOT NULL DEFAULT 0,
    up_count      INT          NOT NULL DEFAULT 0,
    down_count    INT          NOT NULL DEFAULT 0,
    comment_count INT          NOT NULL DEFAULT 0,
    hidden        BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at    DATETIME(6)  NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_post_list (hidden, deleted_at, id),
    INDEX idx_post_pinned (pinned, id),
    INDEX idx_post_user (user_id, id),
    CONSTRAINT fk_post_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
