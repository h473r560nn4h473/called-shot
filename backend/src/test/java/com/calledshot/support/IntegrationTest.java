package com.calledshot.support;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.random.RandomGenerator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.TestcontainersConfiguration;
import com.calledshot.restaurant.FoodGroup;

/**
 * 실제 MariaDB(Testcontainers)로 앱 전체를 띄우는 테스트의 공통 설정. 각 테스트는 끝나면 롤백된다.
 * 카카오·공공데이터 키는 환경변수와 상관없이 비워 둔다(카카오 연동이 필요한 테스트는 KakaoEnabledTest가 다시 켠다).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional
@TestPropertySource(properties = {"kakao.rest-api-key=", "app.admin-email=admin@calledshot.test"})
public abstract class IntegrationTest {

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected JdbcTemplate jdbc;

	@MockitoBean
	protected RandomGenerator randomGenerator;

	/** 공공데이터에서 가져온 한식 가게처럼 넣는다. */
	protected long insertRestaurant(String sourceId, String name, String categoryName, double lat, double lng) {
		return insertRestaurant(sourceId, name, categoryName, FoodGroup.KOREAN, lat, lng, false);
	}

	protected long insertRestaurant(String sourceId, String name, String categoryName, double lat, double lng,
			boolean hidden) {
		return insertRestaurant(sourceId, name, categoryName, FoodGroup.KOREAN, lat, lng, hidden);
	}

	protected long insertRestaurant(String sourceId, String name, FoodGroup group, double lat, double lng) {
		return insertRestaurant(sourceId, name, group.name(), group, lat, lng, false);
	}

	private long insertRestaurant(String sourceId, String name, String categoryName, FoodGroup group, double lat,
			double lng, boolean hidden) {
		Timestamp now = Timestamp.valueOf(LocalDateTime.now());
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
					INSERT INTO restaurant (source, source_id, name, food_group, category_name, address, road_address,
					                        lat, lng, hidden, created_at, updated_at)
					VALUES ('PUBLIC_DATA', ?, ?, ?, ?, '서울 중구 태평로1가 31', '서울 중구 세종대로 110', ?, ?, ?, ?, ?)
					""", Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, sourceId);
			ps.setString(2, name);
			ps.setString(3, group.name());
			ps.setString(4, categoryName);
			ps.setDouble(5, lat);
			ps.setDouble(6, lng);
			ps.setBoolean(7, hidden);
			ps.setTimestamp(8, now);
			ps.setTimestamp(9, now);
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	protected long insertMenu(long restaurantId, String name, Integer price) {
		return insertMenu(restaurantId, name, price, false, false);
	}

	protected long insertMenu(long restaurantId, String name, Integer price, boolean hidden, boolean deleted) {
		Timestamp now = Timestamp.valueOf(LocalDateTime.now());
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
					INSERT INTO menu (restaurant_id, name, price, hidden, deleted_at, created_at, updated_at)
					VALUES (?, ?, ?, ?, ?, ?, ?)
					""", Statement.RETURN_GENERATED_KEYS);
			ps.setLong(1, restaurantId);
			ps.setString(2, name);
			ps.setObject(3, price);
			ps.setBoolean(4, hidden);
			ps.setTimestamp(5, deleted ? now : null);
			ps.setTimestamp(6, now);
			ps.setTimestamp(7, now);
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

}
