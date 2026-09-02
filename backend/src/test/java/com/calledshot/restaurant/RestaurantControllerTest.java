package com.calledshot.restaurant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.calledshot.support.IntegrationTest;

class RestaurantControllerTest extends IntegrationTest {

	@Test
	void detailReturnsRestaurantAndVisibleMenus() throws Exception {
		long id = insertRestaurant("2001", "국밥집", "음식 › 한식 › 국/탕/찌개류", 37.5663, 126.9779);
		insertMenu(id, "순대국밥", 9000);
		insertMenu(id, "숨긴 메뉴", 8000, true, false);
		insertMenu(id, "지운 메뉴", 7000, false, true);

		mockMvc.perform(get("/api/restaurants/{id}", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.name").value("국밥집"))
				.andExpect(jsonPath("$.category").value("음식 › 한식 › 국/탕/찌개류"))
				.andExpect(jsonPath("$.roadAddress").value("서울 중구 세종대로 110"))
				.andExpect(jsonPath("$.lat").value(37.5663))
				.andExpect(jsonPath("$.lng").value(126.9779))
				.andExpect(jsonPath("$.foodGroup").value("KOREAN"))
				.andExpect(jsonPath("$.menus.length()").value(1))
				.andExpect(jsonPath("$.menus[0].name").value("순대국밥"))
				.andExpect(jsonPath("$.menus[0].price").value(9000));
	}

	@Test
	void detailOfUnknownIdIs404() throws Exception {
		mockMvc.perform(get("/api/restaurants/{id}", 999_999))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESTAURANT_NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("가게를 찾을 수 없습니다."));
	}

	@Test
	void detailOfHiddenRestaurantIs404() throws Exception {
		long id = insertRestaurant("2002", "폐업한 집", "음식 › 한식 › 백반/한정식", 37.5663, 126.9779, true);

		mockMvc.perform(get("/api/restaurants/{id}", id))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESTAURANT_NOT_FOUND"));
	}

	@Test
	void detailWithNonNumericIdIs400() throws Exception {
		mockMvc.perform(get("/api/restaurants/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

}
