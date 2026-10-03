package com.calledshot.menu.submission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.restaurant.FoodGroup;
import com.calledshot.support.IntegrationTest;

class MenuSubmissionTest extends IntegrationTest {

	private static final String TWO_ITEMS = "[{\"name\": \"김치찌개\", \"price\": 9000}, {\"name\": \"제육볶음\"}]";

	private long restaurantId;
	private String token;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
	}

	private ResultActions editItems(String accessToken, long submissionId, String itemsJson) throws Exception {
		return mockMvc.perform(put("/api/menu-submissions/{id}", submissionId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"items\": " + itemsJson + "}"));
	}

	private ResultActions cancel(String accessToken, long submissionId) throws Exception {
		return mockMvc.perform(delete("/api/menu-submissions/{id}", submissionId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	@Test
	void submitsPhotoWithItemsAsPending() throws Exception {
		submitMenus(token, restaurantId, TWO_ITEMS)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.photoUrl").value(startsWith("/uploads/menu/")))
				.andExpect(jsonPath("$.items.length()").value(2))
				.andExpect(jsonPath("$.items[0].name").value("김치찌개"))
				.andExpect(jsonPath("$.items[0].price").value(9000))
				.andExpect(jsonPath("$.items[1].price").doesNotExist())
				.andExpect(jsonPath("$.items[1].status").value("PENDING"));

		// 승인 전에는 가게 메뉴에 나오지 않는다.
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu", Integer.class)).isZero();
	}

	@Test
	void namesAreTrimmedAndSpacesCollapsed() throws Exception {
		submitMenus(token, restaurantId, "[{\"name\": \"  김치   찌개 \"}]")
				.andExpect(jsonPath("$.items[0].name").value("김치 찌개"));
	}

	@Test
	void tabsAndUnicodeSpacesAreNormalizedToo() throws Exception {
		// 탭과 줄 없는 공백(NBSP)과 전각 공백도 일반 공백처럼 다룬다. 안 그러면 같은 메뉴가 따로 등록된다.
		submitMenus(token, restaurantId, "[{\"name\": \"김치\\t찌개\"}, {\"name\": \"된장\\u00A0찌개\"},"
				+ " {\"name\": \"부대\\u3000찌개\"}]")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.items[0].name").value("김치 찌개"))
				.andExpect(jsonPath("$.items[1].name").value("된장 찌개"))
				.andExpect(jsonPath("$.items[2].name").value("부대 찌개"));
		submitMenus(token, restaurantId, "[{\"name\": \"김치찌개\"}, {\"name\": \"김치\\u00A0찌개\"}]")
				.andExpect(status().isBadRequest());
	}

	@Test
	void nullItemIs400() throws Exception {
		submitMenus(token, restaurantId, "[null]").andExpect(status().isBadRequest());
	}

	@Test
	void sameNameTwiceInOneRequestIs400() throws Exception {
		submitMenus(token, restaurantId, "[{\"name\": \"김치찌개\"}, {\"name\": \"김치 찌개\"}]")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void invalidItemsAre400() throws Exception {
		submitMenus(token, restaurantId, "[]").andExpect(status().isBadRequest());
		submitMenus(token, restaurantId, "[{\"name\": \" \"}]").andExpect(status().isBadRequest());
		submitMenus(token, restaurantId, "[{\"name\": \"김치찌개\", \"price\": -1}]").andExpect(status().isBadRequest());
	}

	@Test
	void photoIsRequired() throws Exception {
		mockMvc.perform(multipart("/api/restaurants/{id}/menu-submissions", restaurantId)
						.file(new MockMultipartFile("request", "", MediaType.APPLICATION_JSON_VALUE,
								("{\"items\": " + TWO_ITEMS + "}").getBytes(StandardCharsets.UTF_8)))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest());
	}

	@Test
	void hiddenRestaurantIs404() throws Exception {
		long hidden = insertRestaurant("place-2", "숨긴식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0, true);

		submitMenus(token, hidden, TWO_ITEMS)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESTAURANT_NOT_FOUND"));
	}

	@Test
	void convenienceStoreTakesNoMenus() throws Exception {
		long store = insertRestaurant("place-3", "편의점", FoodGroup.CONVENIENCE, 37.5, 127.0);

		submitMenus(token, store, TWO_ITEMS)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("NO_MENUS_FOR_CONVENIENCE"));
	}

	@Test
	void requiresLogin() throws Exception {
		mockMvc.perform(multipart("/api/restaurants/{id}/menu-submissions", restaurantId))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void mySubmissionsAreListedNewestFirst() throws Exception {
		submittedMenus(token, restaurantId, "[{\"name\": \"첫째\"}]");
		submittedMenus(token, restaurantId, "[{\"name\": \"둘째\"}]");

		mockMvc.perform(get("/api/users/me/menu-submissions").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].items[0].name").value("둘째"))
				.andExpect(jsonPath("$.content[0].restaurantName").value("별식당"));
	}

	@Test
	void ownerCanReplaceItemsWhilePending() throws Exception {
		long id = submittedMenus(token, restaurantId, TWO_ITEMS);

		editItems(token, id, "[{\"name\": \"된장찌개\", \"price\": 8000}]")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].name").value("된장찌개"));
	}

	@Test
	void othersCannotEditOrCancel() throws Exception {
		long id = submittedMenus(token, restaurantId, TWO_ITEMS);
		signUp("you@calledshot.test", "다른사람");
		String other = accessTokenFor("you@calledshot.test");

		editItems(other, id, TWO_ITEMS).andExpect(status().isForbidden());
		cancel(other, id).andExpect(status().isForbidden());
	}

	@Test
	void cancelRemovesSubmission() throws Exception {
		long id = submittedMenus(token, restaurantId, TWO_ITEMS);

		cancel(token, id).andExpect(status().isNoContent());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu_submission", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose = 'MENU_BOARD'", Integer.class)).isZero();
	}

	@Test
	void unknownSubmissionIs404() throws Exception {
		cancel(token, 999_999).andExpect(status().isNotFound());
	}

}
