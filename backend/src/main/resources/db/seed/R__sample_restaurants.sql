-- 로컬 개발용 샘플 데이터 (local 프로파일에서만 적용). 영등포구 문래동(위도 37.5178·경도 126.8863) 주변의 가상 가게.
INSERT INTO restaurant (source, source_id, name, food_group, category_name, address, road_address, lat, lng,
                        created_at, updated_at)
VALUES ('PUBLIC_DATA', 'sample-1', '샘플 국밥', 'KOREAN', '음식 › 한식 › 국/탕/찌개류', NULL, '서울 영등포구 샘플로 1', 37.5187000, 126.8863000, NOW(6), NOW(6)),
       ('PUBLIC_DATA', 'sample-2', '샘플 칼국수', 'KOREAN', '음식 › 한식 › 국수/칼국수', NULL, '서울 영등포구 샘플로 2', 37.5165000, 126.8884000, NOW(6), NOW(6)),
       ('PUBLIC_DATA', 'sample-3', '샘플 돈가스', 'JAPANESE', '음식 › 일식 › 돈가스/우동', NULL, '서울 영등포구 샘플로 3', 37.5155000, 126.8834000, NOW(6), NOW(6)),
       ('PUBLIC_DATA', 'sample-4', '샘플 중식당', 'CHINESE', '음식 › 중식 › 중국집', NULL, '서울 영등포구 샘플로 4', 37.5215000, 126.8904000, NOW(6), NOW(6)),
       ('PUBLIC_DATA', 'sample-5', '샘플 호프', 'BAR', '음식 › 주점 › 호프/맥주', NULL, '서울 영등포구 샘플로 5', 37.5175000, 126.8844000, NOW(6), NOW(6)),
       ('PUBLIC_DATA', 'sample-6', '샘플 분식', 'SNACK', '음식 › 기타 간이 › 김밥/만두/분식', NULL, '서울 구로구 샘플로 6', 37.4953000, 126.8863000, NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE name = VALUES(name), food_group = VALUES(food_group), category_name = VALUES(category_name),
                        road_address = VALUES(road_address), lat = VALUES(lat), lng = VALUES(lng), updated_at = NOW(6);

INSERT INTO menu (restaurant_id, name, price, created_at, updated_at)
SELECT r.id, m.name, m.price, NOW(6), NOW(6)
FROM (SELECT 'sample-1' AS place_id, '순대국밥' AS name, 9000 AS price
      UNION ALL SELECT 'sample-1', '뼈해장국', 10000
      UNION ALL SELECT 'sample-1', '수육 백반', 12000
      UNION ALL SELECT 'sample-2', '바지락칼국수', 9500
      UNION ALL SELECT 'sample-2', '들깨칼국수', 10000
      UNION ALL SELECT 'sample-3', '등심돈가스', 11000
      UNION ALL SELECT 'sample-3', '치즈돈가스', 12500) m
JOIN restaurant r ON r.source = 'PUBLIC_DATA' AND r.source_id = m.place_id
WHERE NOT EXISTS (SELECT 1 FROM menu e WHERE e.restaurant_id = r.id AND e.name = m.name);
