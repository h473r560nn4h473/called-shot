-- 전자우편은 글자 그대로 같을 때만 같은 주소로 본다. 기본 비교는 악센트를 무시해 é 와 e 를 같게 본다.
ALTER TABLE users MODIFY email VARCHAR(100) COLLATE utf8mb4_bin NULL;
