-- 작은 칸에 보여 주는 사진(후기 목록)은 원본 대신 작은 사본을 내려보낸다. 사본이 없는 사진은 비어 있다.
ALTER TABLE image ADD COLUMN thumb_path VARCHAR(255) NULL;
