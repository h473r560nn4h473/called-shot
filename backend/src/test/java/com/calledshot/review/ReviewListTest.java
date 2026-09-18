package com.calledshot.review;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class ReviewListTest extends IntegrationTest {

	private long restaurantId;
	private long kimchi;
	private String token;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		kimchi = insertMenu(restaurantId, "김치찌개", 9000);
		signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
	}

	private long write(String accessToken, String content, List<Long> menuIds) throws Exception {
		String today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Seoul"))).toString();
		String body = mockMvc.perform(post("/api/restaurants/{id}/reviews", restaurantId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"rating\": 4, \"content\": \"%s\", \"visitDate\": \"%s\", \"menuIds\": %s}"
								.formatted(content, today, menuIds)))
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private ResultActions list(String query) throws Exception {
		clearPersistenceContext();
		return mockMvc.perform(get("/api/restaurants/{id}/reviews" + query, restaurantId));
	}

	@Test
	void newestFirstWithPagingAndNoLogin() throws Exception {
		write(token, "첫째", List.of());
		write(token, "둘째", List.of());
		write(token, "셋째", List.of());

		list("?size=2")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].content").value("셋째"))
				.andExpect(jsonPath("$.content[1].content").value("둘째"))
				.andExpect(jsonPath("$.totalElements").value(3))
				.andExpect(jsonPath("$.totalPages").value(2));
		list("?size=2&page=1").andExpect(jsonPath("$.content[0].content").value("첫째"));
	}

	@Test
	void hidesDeletedHiddenAndUnapprovedReviews() throws Exception {
		long deleted = write(token, "삭제", List.of());
		long hidden = write(token, "숨김", List.of());
		long pending = write(token, "대기", List.of());
		write(token, "공개", List.of());
		mockMvc.perform(delete("/api/reviews/{id}", deleted).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
		clearPersistenceContext();
		jdbc.update("UPDATE review SET hidden = TRUE WHERE id = ?", hidden);
		jdbc.update("UPDATE review SET status = 'PENDING' WHERE id = ?", pending);

		list("")
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].content").value("공개"));
	}

	@Test
	void withdrawnAuthorIsAnonymous() throws Exception {
		write(token, "탈퇴 전에 씀", List.of());
		mockMvc.perform(delete("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"password\": \"password1\"}"));

		list("")
				.andExpect(jsonPath("$.content[0].content").value("탈퇴 전에 씀"))
				.andExpect(jsonPath("$.content[0].author.nickname").value("탈퇴한 회원"))
				.andExpect(jsonPath("$.content[0].author.id").doesNotExist());
	}

	@Test
	void deletedMenuStillShownInReview() throws Exception {
		write(token, "김치찌개 맛집", List.of(kimchi));
		jdbc.update("UPDATE menu SET deleted_at = NOW(6) WHERE id = ?", kimchi);

		list("").andExpect(jsonPath("$.content[0].menus[0].name").value("김치찌개"));
	}

	@Test
	void hiddenRestaurantIs404() throws Exception {
		jdbc.update("UPDATE restaurant SET hidden = TRUE WHERE id = ?", restaurantId);

		list("").andExpect(status().isNotFound());
	}

	@Test
	void tooLargePageSizeIs400() throws Exception {
		list("?size=51").andExpect(status().isBadRequest());
	}

	@Test
	void myReviewsIncludeRestaurantAndStatus() throws Exception {
		write(token, "내 리뷰", List.of());
		signUp("you@calledshot.test", "다른사람");
		write(accessTokenFor("you@calledshot.test"), "남의 리뷰", List.of());
		clearPersistenceContext();

		mockMvc.perform(get("/api/users/me/reviews").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].content").value("내 리뷰"))
				.andExpect(jsonPath("$.content[0].restaurantName").value("별식당"))
				.andExpect(jsonPath("$.content[0].status").value("APPROVED"));
	}

	@Test
	void myReviewCanBeReadDirectly() throws Exception {
		long id = write(token, "고칠 내 리뷰", List.of());
		clearPersistenceContext();
		mockMvc.perform(get("/api/users/me/reviews/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.content").value("고칠 내 리뷰"))
				.andExpect(jsonPath("$.status").value("APPROVED"));
	}

	@Test
	void myReviewDoesNotExposeOtherMembersOrDeletedReviews() throws Exception {
		long id = write(token, "내 리뷰", List.of());
		signUp("you@calledshot.test", "다른사람");
		String otherToken = accessTokenFor("you@calledshot.test");
		mockMvc.perform(get("/api/users/me/reviews/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/users/me/reviews/{id}", id)).andExpect(status().isUnauthorized());
		jdbc.update("UPDATE review SET deleted_at = NOW(6) WHERE id = ?", id);
		clearPersistenceContext();
		mockMvc.perform(get("/api/users/me/reviews/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNotFound());
	}

}
