-- 추천(+1)·비추천(-1). 리뷰·게시글 공통. (대상·회원)마다 한 표.
CREATE TABLE vote (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    target_type VARCHAR(10) NOT NULL,
    target_id   BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    value       INT         NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_vote_target_user (target_type, target_id, user_id),
    INDEX idx_vote_user (user_id),
    CONSTRAINT fk_vote_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
