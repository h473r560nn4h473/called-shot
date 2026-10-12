-- 탈퇴·연동 해제 때 제공자 쪽 연결도 끊으려고 받아 두는 Refresh 토큰(암호화한 값). 토큰이 필요 없는 제공자는 비워 둔다.
ALTER TABLE social_account ADD COLUMN refresh_token_enc VARCHAR(2048) NULL;
