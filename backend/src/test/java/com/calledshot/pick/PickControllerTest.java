package com.calledshot.pick;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.restaurant.FoodGroup;
import com.calledshot.restaurant.Restaurant;
import com.calledshot.support.IntegrationTest;

class PickControllerTest extends IntegrationTest {

	@Autowired
	EntityManagerFactory entityManagerFactory;

	// 사용자 위치: 서울시청
	private static final double USER_LAT = 37.5663;
	private static final double USER_LNG = 126.9779;

	private ResultActions pick(String radius, String... extraParams) throws Exception {
		var request = get("/api/picks")
				.param("lat", String.valueOf(USER_LAT))
				.param("lng", String.valueOf(USER_LNG))
				.param("radius", radius);
		for (int i = 0; i < extraParams.length; i += 2) {
			request.param(extraParams[i], extraParams[i + 1]);
		}
		return mockMvc.perform(request);
	}

	@Test
	void picksRestaurantAndMenuTogether() throws Exception {
		long id = insertRestaurant("3001", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.56918, USER_LNG);
		insertMenu(id, "순대국밥", 9000);
		insertMenu(id, "뼈해장국", 10000);
		when(randomGenerator.nextInt(2)).thenReturn(1);

		pick("500")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurant.id").value(id))
				.andExpect(jsonPath("$.restaurant.name").value("국밥집"))
				.andExpect(jsonPath("$.restaurant.category").value("음식 › 한식 › 국/탕/찌개류"))
				.andExpect(jsonPath("$.restaurant.foodGroup").value("KOREAN"))
				.andExpect(jsonPath("$.menu.name").value("뼈해장국"))
				.andExpect(jsonPath("$.menu.price").value(10000))
				.andExpect(jsonPath("$.menu.isDefault").value(false))
				.andExpect(jsonPath("$.distanceM", allOf(greaterThanOrEqualTo(315), lessThanOrEqualTo(325))));
	}

	@Test
	void menuIsEmptyWhenNoMenus() throws Exception {
		insertRestaurant("3002", "메뉴 없는 집", "음식 › 한식 › 백반/한정식", 37.5665, USER_LNG);

		pick("500")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurant.name").value("메뉴 없는 집"))
				.andExpect(jsonPath("$.menu").value(nullValue()));
	}

	@Test
	void restaurantsOutsideRadiusAreSkipped() throws Exception {
		insertRestaurant("3003", "600m 떨어진 집", "음식 › 한식 › 백반/한정식", 37.5717, USER_LNG);

		pick("500")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NO_RESTAURANT_IN_RADIUS"))
				.andExpect(jsonPath("$.message").value("반경 안에 음식점이 없습니다."));
	}

	@Test
	void defaultGroupsSkipBarCafeConvenienceCafeteria() throws Exception {
		insertRestaurant("3004", "호프집", FoodGroup.BAR, 37.5665, USER_LNG);
		insertRestaurant("3011", "카페", FoodGroup.CAFE, 37.5665, USER_LNG);
		insertRestaurant("3012", "편의점", FoodGroup.CONVENIENCE, 37.5665, USER_LNG);
		insertRestaurant("3013", "구내식당", FoodGroup.CAFETERIA, 37.5665, USER_LNG);
		insertRestaurant("3005", "국밥집", FoodGroup.KOREAN, 37.5665, USER_LNG);

		pick("500")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurant.name").value("국밥집"));
		verify(randomGenerator).nextInt(1);
	}

	@Test
	void groupsFilterKeepsOnlyChosenKinds() throws Exception {
		insertRestaurant("3006", "호프집", FoodGroup.BAR, 37.5665, USER_LNG);
		insertRestaurant("3007", "국밥집", FoodGroup.KOREAN, 37.5665, USER_LNG);

		pick("500", "groups", "BAR")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurant.name").value("호프집"));
		verify(randomGenerator).nextInt(1);
	}

	@Test
	void groupsTakeCommaSeparatedValues() throws Exception {
		insertRestaurant("3014", "호프집", FoodGroup.BAR, 37.5665, USER_LNG);
		insertRestaurant("3015", "국밥집", FoodGroup.KOREAN, 37.5665, USER_LNG);
		insertRestaurant("3016", "카페", FoodGroup.CAFE, 37.5665, USER_LNG);

		pick("500", "groups", "BAR,KOREAN")
				.andExpect(status().isOk());
		verify(randomGenerator).nextInt(2);
	}

	@Test
	void convenienceStorePicksCommonMenu() throws Exception {
		insertRestaurant("3017", "편의점", FoodGroup.CONVENIENCE, 37.5665, USER_LNG);
		when(randomGenerator.nextInt(ConvenienceMenus.NAMES.size())).thenReturn(2);

		pick("500", "groups", "CONVENIENCE")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurant.foodGroup").value("CONVENIENCE"))
				.andExpect(jsonPath("$.menu.name").value("삼각김밥"))
				.andExpect(jsonPath("$.menu.id").isEmpty())
				.andExpect(jsonPath("$.menu.price").isEmpty())
				.andExpect(jsonPath("$.menu.isDefault").value(true));
	}

	@Test
	void hiddenRestaurantNeverPicked() throws Exception {
		insertRestaurant("3008", "폐업한 집", "음식 › 한식 › 백반/한정식", 37.5665, USER_LNG, true);

		pick("500")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NO_RESTAURANT_IN_RADIUS"));
	}

	@Test
	void pickIsLogged() throws Exception {
		long id = insertRestaurant("3009", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5665, USER_LNG);
		long menuId = insertMenu(id, "순대국밥", 9000);

		pick("500").andExpect(status().isOk());

		Map<String, Object> log = jdbc.queryForMap("SELECT restaurant_id, menu_id, user_id, radius_m FROM pick_log");
		assertThat(log)
				.containsEntry("restaurant_id", id)
				.containsEntry("menu_id", menuId)
				.containsEntry("radius_m", 500)
				.containsEntry("user_id", null);
	}

	@Test
	void invalidRadiusIs400WithFieldError() throws Exception {
		pick("700")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("radius"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("반경은 300, 500, 1000, 2000 중 하나여야 합니다."));
	}

	@Test
	void malformedLatIs400WithFieldError() throws Exception {
		mockMvc.perform(get("/api/picks").param("lat", "abc").param("lng", "126.9779").param("radius", "500"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("lat"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("형식이 올바르지 않습니다."));
	}

	@Test
	void outOfRangeLngIs400() throws Exception {
		mockMvc.perform(get("/api/picks").param("lat", "37.5663").param("lng", "200").param("radius", "500"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("lng"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("경도가 올바르지 않습니다."));
	}

	@Test
	void missingParamsAre400() throws Exception {
		mockMvc.perform(get("/api/picks"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"))
				.andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("lat", "lng", "radius")));
	}

	@Test
	void onlyBarsNearbyIsNotFoundByDefault() throws Exception {
		insertRestaurant("3010", "호프집", FoodGroup.BAR, 37.5665, USER_LNG);

		pick("500")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NO_RESTAURANT_IN_RADIUS"));
	}

	@Test
	void unknownGroupIs400WithFieldError() throws Exception {
		pick("500", "groups", "PIZZA")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("groups"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("형식이 올바르지 않습니다."));
	}

	@Test
	void pickLoadsOnlyTheChosenRestaurant() throws Exception {
		for (int i = 0; i < 20; i++) {
			insertRestaurant("39" + i, "국밥집 " + i, FoodGroup.KOREAN, 37.5665 + i * 0.0001, USER_LNG);
		}
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		pick("500").andExpect(status().isOk());

		assertThat(statistics.getEntityStatistics(Restaurant.class.getName()).getLoadCount()).isEqualTo(1);
	}

	@Test
	void notANumberLatitudeIsReportedOnce() throws Exception {
		mockMvc.perform(get("/api/picks?lat=NaN&lng=127.0&radius=500"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.length()").value(1))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("lat"));
	}

}
