-- 인증코드를 요청한 브라우저(표)와 접속 IP 에 묶는다. 둘 다 원문 대신 SHA-256 해시만 둔다.
-- 표가 있어야 코드를 확인할 수 있고 발송 한도는 주소와 IP 마다 센다. 이전 행은 NULL 이고 10분 뒤면 쓸모없다.
-- 같은 브라우저가 다시 요청하면 같은 표를 다시 쓰므로 표는 유일하지 않다.
ALTER TABLE email_verification
    ADD COLUMN ticket_hash CHAR(64) NULL AFTER code_hash,
    ADD COLUMN client_key  CHAR(64) NULL AFTER ticket_hash,
    ADD INDEX idx_email_verification_ticket (ticket_hash),
    ADD INDEX idx_email_verification_client (email, purpose, client_key);
