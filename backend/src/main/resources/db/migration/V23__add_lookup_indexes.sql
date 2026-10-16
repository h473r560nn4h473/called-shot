-- 계시 후보와 가게 이름 검색이 인덱스만 읽고 끝나게 숨김 여부·음식 분류·이름까지 담는다.
-- 앞쪽이 (lat lng) 그대로라 옛 인덱스를 쓰던 조회도 이 인덱스를 쓴다.
ALTER TABLE restaurant
    ADD INDEX idx_restaurant_geo (lat, lng, hidden, food_group, name),
    DROP INDEX idx_restaurant_lat_lng;

-- 관리자 화면의 숨긴 가게 목록이 표 전체를 훑지 않게 한다.
ALTER TABLE restaurant ADD INDEX idx_restaurant_hidden (hidden);

-- 만료된 재발급 토큰을 지우는 작업이 표 전체를 훑지 않게 한다.
ALTER TABLE refresh_token ADD INDEX idx_refresh_token_expires (expires_at);
