package com.calledshot.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class ReviewTest extends IntegrationTest {

	private long restaurantId;
	private long kimchi;
	private long jeyuk;
	private String token;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		kimchi = insertMenu(restaurantId, "김치찌개", 9000);
		jeyuk = insertMenu(restaurantId, "제육볶음", 10000);
		signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
	}

	private String body(int rating, String content, List<Long> menuIds) {
		return reviewJson(rating, content, today(), menuIds.toString());
	}

	private ResultActions remove(String accessToken, long reviewId) throws Exception {
		return mockMvc.perform(delete("/api/reviews/{id}", reviewId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	@Test
	void createsReviewWithEatenMenus() throws Exception {
		writeReview(token, restaurantId, body(5, "맛있어요", List.of(kimchi, jeyuk)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.rating").value(5))
				.andExpect(jsonPath("$.content").value("맛있어요"))
				.andExpect(jsonPath("$.visitDate").value(today()))
				.andExpect(jsonPath("$.author.nickname").value("별지기"))
				.andExpect(jsonPath("$.menus[*].name").value(contains("김치찌개", "제육볶음")));
	}

	@Test
	void menusAreOptional() throws Exception {
		writeReview(token, restaurantId, "{\"rating\": 3, \"content\": \"보통\", \"visitDate\": \"%s\"}".formatted(today()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.menus").isEmpty());
	}

	@Test
	void menuOfAnotherRestaurantIs400() throws Exception {
		long other = insertRestaurant("place-2", "다른식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		long otherMenu = insertMenu(other, "냉면", 11000);

		writeReview(token, restaurantId, body(4, "맛있어요", List.of(otherMenu)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void deletedOrHiddenMenuIs400() throws Exception {
		long deleted = insertMenu(restaurantId, "단종메뉴", 5000, false, true);
		long hidden = insertMenu(restaurantId, "숨긴메뉴", 5000, true, false);

		writeReview(token, restaurantId, body(4, "맛있어요", List.of(deleted))).andExpect(status().isBadRequest());
		writeReview(token, restaurantId, body(4, "맛있어요", List.of(hidden))).andExpect(status().isBadRequest());
		writeReview(token, restaurantId, body(4, "맛있어요", List.of(999_999L))).andExpect(status().isBadRequest());
	}

	@Test
	void futureVisitDateIs400() throws Exception {
		String tomorrow = LocalDate.parse(today()).plusDays(1).toString();

		writeReview(token, restaurantId, reviewJson(4, "맛있어요", tomorrow, "[]")).andExpect(status().isBadRequest());
	}

	@Test
	void invalidFieldsAre400() throws Exception {
		writeReview(token, restaurantId, body(0, "맛있어요", List.of()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("rating"));
		writeReview(token, restaurantId, body(6, "맛있어요", List.of())).andExpect(status().isBadRequest());
		writeReview(token, restaurantId, body(5, " ", List.of())).andExpect(status().isBadRequest());
		writeReview(token, restaurantId, body(5, "가".repeat(2001), List.of())).andExpect(status().isBadRequest());
	}

	@Test
	void tooManyMenusIs400() throws Exception {
		List<Long> menus = new ArrayList<>();
		for (int i = 0; i < 11; i++) {
			menus.add(insertMenu(restaurantId, "메뉴" + i, 1000));
		}

		writeReview(token, restaurantId, body(5, "많이 먹음", menus)).andExpect(status().isBadRequest());
	}

	@Test
	void hiddenRestaurantIs404() throws Exception {
		long hidden = insertRestaurant("place-3", "숨긴식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0, true);

		writeReview(token, hidden, body(5, "맛있어요", List.of())).andExpect(status().isNotFound());
	}

	@Test
	void requiresLogin() throws Exception {
		mockMvc.perform(multipart("/api/restaurants/{id}/reviews", restaurantId)
						.file(jsonPart(body(5, "맛있어요", List.of()))))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void authorCanEdit() throws Exception {
		long id = writtenReview(token, restaurantId, body(3, "보통", List.of(kimchi)));

		editReview(token, id, body(4, "다시 가 보니 괜찮음", List.of(jeyuk)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rating").value(4))
				.andExpect(jsonPath("$.content").value("다시 가 보니 괜찮음"))
				.andExpect(jsonPath("$.menus[*].name").value(contains("제육볶음")));
	}

	@Test
	void editResponseHasFreshUpdatedAtEvenForMenuOnlyChange() throws Exception {
		long id = writtenReview(token, restaurantId, body(3, "보통", List.of(kimchi)));
		clearPersistenceContext();
		jdbc.update("UPDATE review SET created_at = '2026-01-01 12:00:00', updated_at = '2026-01-01 12:00:00'"
				+ " WHERE id = ?", id);

		// 별점·내용·방문일은 그대로 두고 먹은 메뉴만 바꾼다.
		String response = editReview(token, id, body(3, "보통", List.of(jeyuk)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertThat((String) JsonPath.read(response, "$.updatedAt")).doesNotStartWith("2026-01-01");
		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT updated_at FROM review WHERE id = ?", String.class, id))
				.doesNotStartWith("2026-01-01");
	}

	@Test
	void othersCannotEditOrDelete() throws Exception {
		long id = writtenReview(token, restaurantId, body(3, "보통", List.of()));
		signUp("you@calledshot.test", "다른사람");
		String other = accessTokenFor("you@calledshot.test");

		editReview(other, id, body(1, "남의 리뷰", List.of())).andExpect(status().isForbidden());
		remove(other, id).andExpect(status().isForbidden());
	}

	@Test
	void deleteIsSoft() throws Exception {
		long id = writtenReview(token, restaurantId, body(3, "보통", List.of(kimchi)));

		remove(token, id).andExpect(status().isNoContent());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT deleted_at FROM review WHERE id = ?", Object.class, id)).isNotNull();
		editReview(token, id, body(3, "보통", List.of())).andExpect(status().isNotFound());
		remove(token, id).andExpect(status().isNotFound());
	}

	@Test
	void atMostTenPendingReviewsPerMember() throws Exception {
		for (int i = 0; i < 10; i++) {
			writeReview(token, restaurantId, body(4, "맛있어요", List.of())).andExpect(status().isCreated());
		}

		writeReview(token, restaurantId, body(4, "맛있어요", List.of()))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("TOO_MANY_PENDING_REVIEWS"));
	}

	@Test
	void approvedReviewsFreeASlot() throws Exception {
		long first = writtenReview(token, restaurantId, body(4, "맛있어요", List.of()));
		for (int i = 0; i < 9; i++) {
			writeReview(token, restaurantId, body(4, "맛있어요", List.of()));
		}
		approveReview(first);

		writeReview(token, restaurantId, body(4, "맛있어요", List.of())).andExpect(status().isCreated());
	}

}
