-- 약관 동의 시각과 그때 동의한 약관 판. 외부 계정으로 처음 온 회원은 동의하기 전까지 비어 있다.
ALTER TABLE users
    ADD COLUMN terms_agreed_at DATETIME(6) NULL,
    ADD COLUMN terms_version VARCHAR(20) NULL;
