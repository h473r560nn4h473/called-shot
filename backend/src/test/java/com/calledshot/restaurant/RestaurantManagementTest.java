package com.calledshot.restaurant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.calledshot.support.IntegrationTest;

class RestaurantManagementTest extends IntegrationTest {

	private String adminToken;
	private long restaurantId;

	@BeforeEach
	void setUp() throws Exception {
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		insertRestaurant("1002", "고둥분식", "음식 › 기타 간이 › 김밥/만두/분식", 37.5665, 126.9781);
	}

	private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
		ResultActions result = mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken));
		clearPersistenceContext();
		return result;
	}

	private ResultActions hide(long id, String reason) throws Exception {
		return asAdmin(post("/api/admin/restaurants/{id}/hide", id).contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"%s\"}".formatted(reason)));
	}

	@Test
	void hiddenRestaurantLeavesPublicViewsUntilUnhidden() throws Exception {
		hide(restaurantId, "폐업").andExpect(status().isNoContent());

		mockMvc.perform(get("/api/restaurants/{id}", restaurantId)).andExpect(status().isNotFound());
		asAdmin(get("/api/admin/restaurants").param("hidden", "true"))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].hiddenReason").value("폐업"))
				.andExpect(jsonPath("$.content[0].source").value("PUBLIC_DATA"));

		asAdmin(post("/api/admin/restaurants/{id}/unhide", restaurantId)).andExpect(status().isNoContent());
		mockMvc.perform(get("/api/restaurants/{id}", restaurantId)).andExpect(status().isOk());
		asAdmin(get("/api/admin/restaurants").param("q", "별"))
				.andExpect(jsonPath("$.content[0].hidden").value(false))
				.andExpect(jsonPath("$.content[0].hiddenReason").doesNotExist());
	}

	@Test
	void hidingIsLoggedWithReason() throws Exception {
		hide(restaurantId, "폐업");

		asAdmin(get("/api/admin/action-logs?targetType=RESTAURANT&targetId=" + restaurantId))
				.andExpect(jsonPath("$.content[0].action").value("HIDE"))
				.andExpect(jsonPath("$.content[0].memo").value("폐업"));
	}

	@Test
	void searchesByName() throws Exception {
		asAdmin(get("/api/admin/restaurants").param("q", "분식"))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].name").value("고둥분식"));
		asAdmin(get("/api/admin/restaurants")).andExpect(jsonPath("$.totalElements").value(2));
	}

	@Test
	void hideNeedsReasonAndExistingRestaurant() throws Exception {
		hide(restaurantId, " ").andExpect(status().isBadRequest());
		hide(999_999, "폐업").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESTAURANT_NOT_FOUND"));
	}

}
