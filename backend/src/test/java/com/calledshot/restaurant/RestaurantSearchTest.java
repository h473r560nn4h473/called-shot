package com.calledshot.restaurant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

/** 저장된 가게를 내 위치 근처에서 이름으로 찾는다. */
class RestaurantSearchTest extends IntegrationTest {

	@Autowired
	EntityManagerFactory entityManagerFactory;

	private ResultActions search(String query) throws Exception {
		return mockMvc.perform(get("/api/restaurants/search")
				.param("query", query)
				.param("lat", "37.5178")
				.param("lng", "126.8863"));
	}

	@Test
	void searchFindsByNameNearestFirst() throws Exception {
		insertRestaurant("7001", "먼 국밥", "음식 › 한식 › 국/탕/찌개류", 37.5278, 126.8863);
		insertRestaurant("7002", "가까운 국밥", "음식 › 한식 › 국/탕/찌개류", 37.5188, 126.8863);
		insertRestaurant("7003", "칼국수집", "음식 › 한식 › 국수/칼국수", 37.5187, 126.8863);

		search("국밥")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].name").value("가까운 국밥"))
				.andExpect(jsonPath("$[0].foodGroup").value("KOREAN"))
				.andExpect(jsonPath("$[1].name").value("먼 국밥"));
	}

	@Test
	void searchSkipsHiddenAndFarAway() throws Exception {
		insertRestaurant("7004", "문래 국밥", "음식 › 한식 › 국/탕/찌개류", 37.5187, 126.8863);
		insertRestaurant("7005", "폐업 국밥", "음식 › 한식 › 국/탕/찌개류", 37.5187, 126.8863, true);
		insertRestaurant("7006", "부산 국밥", "음식 › 한식 › 국/탕/찌개류", 35.1587, 129.1604);

		search("국밥")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].name").value("문래 국밥"));
	}

	@Test
	void searchReturnsAtMostThirty() throws Exception {
		for (int i = 0; i < 35; i++) {
			insertRestaurant("71" + i, "국밥집 " + i, "음식 › 한식 › 국/탕/찌개류", 37.5180 + i * 0.0001, 126.8863);
		}

		search("국밥")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(30));
	}

	@Test
	void percentSignIsSearchedAsIs() throws Exception {
		insertRestaurant("7301", "100% 국밥", "음식 › 한식 › 국/탕/찌개류", 37.5187, 126.8863);
		insertRestaurant("7302", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5187, 126.8863);

		search("%")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].name").value("100% 국밥"));
	}

	@Test
	void searchLoadsOnlyTheRowsItReturns() throws Exception {
		for (int i = 0; i < 40; i++) {
			insertRestaurant("72" + i, "국밥집 " + i, "음식 › 한식 › 국/탕/찌개류", 37.5180 + i * 0.0001, 126.8863);
		}
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		search("국밥").andExpect(status().isOk());

		assertThat(statistics.getEntityStatistics(Restaurant.class.getName()).getLoadCount()).isLessThanOrEqualTo(30);
	}

}
