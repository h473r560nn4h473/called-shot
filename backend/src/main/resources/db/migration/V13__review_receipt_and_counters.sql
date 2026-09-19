-- 리뷰 영수증·관리자 처리 기록 그리고 목록 표시·정렬용 카운터(추천·비추천·댓글 수).
ALTER TABLE review
    ADD COLUMN receipt_image_id BIGINT       NULL AFTER status,
    ADD COLUMN reject_reason    VARCHAR(200) NULL AFTER receipt_image_id,
    ADD COLUMN reviewed_by      BIGINT       NULL AFTER reject_reason,
    ADD COLUMN reviewed_at      DATETIME(6)  NULL AFTER reviewed_by,
    ADD COLUMN up_count         INT          NOT NULL DEFAULT 0 AFTER reviewed_at,
    ADD COLUMN down_count       INT          NOT NULL DEFAULT 0 AFTER up_count,
    ADD COLUMN comment_count    INT          NOT NULL DEFAULT 0 AFTER down_count,
    ADD CONSTRAINT fk_review_receipt FOREIGN KEY (receipt_image_id) REFERENCES image (id),
    ADD CONSTRAINT fk_review_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (id),
    ADD INDEX idx_review_status (status, id),
    ADD INDEX idx_review_reviewed_at (reviewed_at);
