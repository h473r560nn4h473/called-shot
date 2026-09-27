package com.calledshot.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/** 신고로 숨겨진 내 리뷰·글은 내 목록에서 숨김 표시와 함께 보이고 다른 사람에게는 없는 것처럼 보인다. */
class MyHiddenContentTest extends IntegrationTest {

	private String ownerToken;
	private String otherToken;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "별지기");
		ownerToken = accessTokenFor("me@calledshot.test");
		otherToken = tokenOf(insertUser("다른사람"));
	}

	private long writePost(String title) throws Exception {
		String body = mockMvc.perform(post("/api/posts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\": \"%s\", \"contentHtml\": \"<p>본문</p>\"}".formatted(title)))
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	@Test
	void myReviewsShowHiddenFlag() throws Exception {
		long restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		long reviewId = writtenReview(ownerToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		approveReview(reviewId);
		jdbc.update("UPDATE review SET hidden = TRUE WHERE id = ?", reviewId);
		clearPersistenceContext();

		mockMvc.perform(get("/api/users/me/reviews").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(jsonPath("$.content[0].id").value(reviewId))
				.andExpect(jsonPath("$.content[0].hidden").value(true));
	}

	@Test
	void hiddenReviewCannotBeEditedOrDeleted() throws Exception {
		long restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		long reviewId = writtenReview(ownerToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		approveReview(reviewId);
		jdbc.update("UPDATE review SET hidden = TRUE WHERE id = ?", reviewId);
		clearPersistenceContext();

		editReview(ownerToken, reviewId, reviewJson(5, "고친 내용", today(), "[]"))
				.andExpect(status().isNotFound());
		mockMvc.perform(delete("/api/reviews/{id}", reviewId).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void hiddenMenuLeavesReviewMenus() throws Exception {
		long restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		long shown = insertMenu(restaurantId, "김치찌개", 9000);
		long hidden = insertMenu(restaurantId, "이상한메뉴", 1000);
		long reviewId = writtenReview(ownerToken, restaurantId,
				reviewJson(5, "맛있어요", today(), "[%d, %d]".formatted(shown, hidden)));
		approveReview(reviewId);
		jdbc.update("UPDATE menu SET hidden = TRUE WHERE id = ?", hidden);
		clearPersistenceContext();

		mockMvc.perform(get("/api/restaurants/{id}/reviews", restaurantId))
				.andExpect(jsonPath("$.content[0].menus.length()").value(1))
				.andExpect(jsonPath("$.content[0].menus[0].name").value("김치찌개"));
	}

	@Test
	void myPostsListsOwnPostsWithHiddenFlag() throws Exception {
		long shown = writePost("보이는 글");
		long hidden = writePost("숨겨진 글");
		long deleted = writePost("지운 글");
		mockMvc.perform(delete("/api/posts/{id}", deleted).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken));
		mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"남의 글\", \"contentHtml\": \"<p>본문</p>\"}"));
		jdbc.update("UPDATE post SET hidden = TRUE WHERE id = ?", hidden);
		clearPersistenceContext();

		mockMvc.perform(get("/api/users/me/posts").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].id").value(hidden))
				.andExpect(jsonPath("$.content[0].hidden").value(true))
				.andExpect(jsonPath("$.content[1].id").value(shown))
				.andExpect(jsonPath("$.content[1].hidden").value(false));
	}

	@Test
	void myPostsNeedsLogin() throws Exception {
		mockMvc.perform(get("/api/users/me/posts")).andExpect(status().isUnauthorized());
	}

	@Test
	void hiddenPostDetailOnlyForAuthor() throws Exception {
		long postId = writePost("숨겨진 글");
		jdbc.update("UPDATE post SET hidden = TRUE WHERE id = ?", postId);
		clearPersistenceContext();

		mockMvc.perform(get("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hidden").value(true));
		mockMvc.perform(get("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isNotFound());
		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT view_count FROM post WHERE id = ?", Integer.class, postId)).isZero();
	}

	@Test
	void publicPostDetailSaysNotHidden() throws Exception {
		long postId = writePost("보이는 글");
		clearPersistenceContext();
		mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(jsonPath("$.hidden").value(false));
	}

}
