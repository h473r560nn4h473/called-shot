package com.calledshot.comment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class MyCommentTest extends IntegrationTest {

	private String token;
	private String otherToken;
	private long postId;
	private long restaurantId;
	private long reviewId;

	@BeforeEach
	void setUp() throws Exception {
		signUp("me@calledshot.test", "댓글주인");
		token = accessTokenFor("me@calledshot.test");
		signUp("you@calledshot.test", "다른회원");
		otherToken = accessTokenFor("you@calledshot.test");
		String body = mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\":\"GENERAL\",\"title\":\"점심 이야기\",\"contentHtml\":\"<p>점심</p>\",\"pinned\":false}"))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		postId = ((Number) JsonPath.read(body, "$.id")).longValue();
		restaurantId = insertRestaurant("my-comments", "별 국밥", "한식", 37.5, 127.0);
		reviewId = writtenReview(otherToken, restaurantId, reviewJson(4, "맛있어요", today(), "[]"));
		approveReview(reviewId);
	}

	private long write(String writer, String kind, long targetId, String content, Long parentId) throws Exception {
		String body = mockMvc.perform(post("/api/{kind}/{id}/comments", kind, targetId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + writer)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"%s\",\"parentId\":%s}".formatted(content, parentId)))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private ResultActions mine() throws Exception {
		clearPersistenceContext();
		return mockMvc.perform(get("/api/users/me/comments").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	@Test
	void includesOnlyMyCommentsAndRepliesWithOriginalLocations() throws Exception {
		long root = write(otherToken, "posts", postId, "다른 사람 댓글", null);
		write(token, "posts", postId, "내 답글", root);
		write(token, "reviews", reviewId, "리뷰에 쓴 댓글", null);
		long deleted = write(token, "posts", postId, "삭제한 댓글", null);
		jdbc.update("UPDATE comment SET deleted_at = NOW(6) WHERE id = ?", deleted);

		mine().andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].content").value("리뷰에 쓴 댓글"))
				.andExpect(jsonPath("$.content[0].targetType").value("REVIEW"))
				.andExpect(jsonPath("$.content[0].targetLabel").value("별 국밥"))
				.andExpect(jsonPath("$.content[0].restaurantId").value(restaurantId))
				.andExpect(jsonPath("$.content[1].content").value("내 답글"))
				.andExpect(jsonPath("$.content[1].targetId").value(postId))
				.andExpect(jsonPath("$.content[1].targetLabel").value("점심 이야기"))
				.andExpect(jsonPath("$.content[1].restaurantId").doesNotExist());
	}

	@Test
	void hiddenOwnCommentRemainsButUnavailableOriginalIsNotDisclosed() throws Exception {
		long id = write(token, "posts", postId, "숨겨진 내 댓글", null);
		jdbc.update("UPDATE comment SET hidden = TRUE WHERE id = ?", id);
		jdbc.update("UPDATE post SET hidden = TRUE WHERE id = ?", postId);

		mine().andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].content").value("숨겨진 내 댓글"))
				.andExpect(jsonPath("$.content[0].hidden").value(true))
				.andExpect(jsonPath("$.content[0].targetLabel").doesNotExist());
	}

	@Test
	void hiddenRestaurantAndDeletedReviewHaveNoDestination() throws Exception {
		write(token, "reviews", reviewId, "가게 리뷰 댓글", null);
		jdbc.update("UPDATE restaurant SET hidden = TRUE WHERE id = ?", restaurantId);
		mine().andExpect(jsonPath("$.content[0].targetLabel").doesNotExist())
				.andExpect(jsonPath("$.content[0].restaurantId").doesNotExist());
		jdbc.update("UPDATE restaurant SET hidden = FALSE WHERE id = ?", restaurantId);
		jdbc.update("UPDATE review SET deleted_at = NOW(6) WHERE id = ?", reviewId);
		mine().andExpect(jsonPath("$.content[0].targetLabel").doesNotExist())
				.andExpect(jsonPath("$.content[0].restaurantId").doesNotExist());
	}

	@Test
	void pagesNewestFirstAndValidatesRequests() throws Exception {
		write(token, "posts", postId, "첫째", null);
		write(token, "posts", postId, "둘째", null);
		write(token, "posts", postId, "셋째", null);
		clearPersistenceContext();
		mockMvc.perform(get("/api/users/me/comments").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.param("size", "2").param("page", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(3))
				.andExpect(jsonPath("$.totalPages").value(2))
				.andExpect(jsonPath("$.content[0].content").value("첫째"));
		mockMvc.perform(get("/api/users/me/comments")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/users/me/comments").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.param("page", "-1")).andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/users/me/comments").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.param("size", "51")).andExpect(status().isBadRequest());
	}

}
