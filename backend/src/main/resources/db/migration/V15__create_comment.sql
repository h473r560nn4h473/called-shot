-- 댓글(리뷰·게시글 공통). 답글은 모두 루트 댓글(parent_id)에 붙고 답글의 답글은 대상 작성자를 mention_user_id 에 둔다.
CREATE TABLE comment (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    target_type     VARCHAR(10)   NOT NULL,
    target_id       BIGINT        NOT NULL,
    parent_id       BIGINT        NULL,
    mention_user_id BIGINT        NULL,
    user_id         BIGINT        NOT NULL,
    content         VARCHAR(1000) NOT NULL,
    hidden          BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at      DATETIME(6)   NULL,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_comment_target (target_type, target_id, parent_id, id),
    INDEX idx_comment_parent (parent_id, id),
    CONSTRAINT fk_comment_parent FOREIGN KEY (parent_id) REFERENCES comment (id),
    CONSTRAINT fk_comment_mention_user FOREIGN KEY (mention_user_id) REFERENCES users (id),
    CONSTRAINT fk_comment_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
