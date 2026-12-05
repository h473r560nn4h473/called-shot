package com.calledshot.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class CommentTest extends IntegrationTest {

	private long restaurantId;
	private String meToken;
	private String youToken;
	private long reviewId;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		signUp("me@calledshot.test", "별지기");
		meToken = accessTokenFor("me@calledshot.test");
		signUp("you@calledshot.test", "댓글러");
		youToken = accessTokenFor("you@calledshot.test");
		reviewId = publicReview();
	}

	private long publicReview() throws Exception {
		long id = writtenReview(meToken, restaurantId, reviewJson(4, "맛있어요", today(), "[]"));
		approveReview(id);
		return id;
	}

	private ResultActions comment(String token, long review, String content, Long parentId) throws Exception {
		return mockMvc.perform(post("/api/reviews/{id}/comments", review)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"%s\", \"parentId\": %s}".formatted(content, parentId)));
	}

	private long commented(String token, String content, Long parentId) throws Exception {
		String body = comment(token, reviewId, content, parentId).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private ResultActions list() throws Exception {
		clearPersistenceContext();
		return mockMvc.perform(get("/api/reviews/{id}/comments", reviewId));
	}

	private ResultActions remove(String token, long commentId) throws Exception {
		return mockMvc.perform(delete("/api/comments/{id}", commentId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	@Test
	void rootCommentsWithRepliesArePublic() throws Exception {
		long root = commented(youToken, "어디 있는 가게예요?", null);
		commented(meToken, "문래동이에요", root);

		list()
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].content").value("어디 있는 가게예요?"))
				.andExpect(jsonPath("$.content[0].author.nickname").value("댓글러"))
				.andExpect(jsonPath("$.content[0].replies.length()").value(1))
				.andExpect(jsonPath("$.content[0].replies[0].content").value("문래동이에요"))
				.andExpect(jsonPath("$.content[0].replies[0].mentionNickname").doesNotExist());
	}

	@Test
	void replyToReplyAttachesToRootAndMentionsItsAuthor() throws Exception {
		long root = commented(youToken, "질문", null);
		long reply = commented(meToken, "답변", root);

		comment(youToken, reviewId, "고마워요", reply)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.mentionNickname").value("별지기"));

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT parent_id FROM comment WHERE content = '고마워요'", Long.class))
				.isEqualTo(root);
		list().andExpect(jsonPath("$.content[0].replies[1].mentionNickname").value("별지기"));
	}

	@Test
	void mentionShowsCurrentNickname() throws Exception {
		long root = commented(youToken, "질문", null);
		long reply = commented(meToken, "답변", root);
		commented(youToken, "고마워요", reply);
		mockMvc.perform(patch("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + meToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nickname\": \"새이름\"}"));

		list().andExpect(jsonPath("$.content[0].replies[1].mentionNickname").value("새이름"));
	}

	@Test
	void withdrawnAuthorIsAnonymous() throws Exception {
		commented(youToken, "탈퇴 전 댓글", null);
		mockMvc.perform(delete("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + youToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"password\": \"password1\"}"));

		list()
				.andExpect(jsonPath("$.content[0].author.nickname").value("소멸한 회원"))
				.andExpect(jsonPath("$.content[0].author.id").doesNotExist());
	}

	@Test
	void parentFromAnotherReviewIs400() throws Exception {
		long otherReview = publicReview();
		long otherRoot = mockMvcComment(otherReview);

		comment(youToken, reviewId, "엉뚱한 답글", otherRoot).andExpect(status().isBadRequest());
	}

	private long mockMvcComment(long review) throws Exception {
		String body = comment(youToken, review, "다른 리뷰 댓글", null).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	@Test
	void replyToDeletedCommentIs404() throws Exception {
		long root = commented(youToken, "지울 댓글", null);
		remove(youToken, root);

		comment(meToken, reviewId, "늦은 답글", root).andExpect(status().isNotFound());
	}

	@Test
	void deletedRootWithRepliesStaysAsPlaceholder() throws Exception {
		long root = commented(youToken, "지울 댓글", null);
		commented(meToken, "남는 답글", root);

		remove(youToken, root).andExpect(status().isNoContent());

		list()
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].deleted").value(true))
				.andExpect(jsonPath("$.content[0].content").doesNotExist())
				.andExpect(jsonPath("$.content[0].author").doesNotExist())
				.andExpect(jsonPath("$.content[0].replies[0].content").value("남는 답글"));
	}

	@Test
	void deletedRootWithoutRepliesDisappears() throws Exception {
		long root = commented(youToken, "지울 댓글", null);

		remove(youToken, root);

		list().andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void onlyAuthorCanEditOrDelete() throws Exception {
		long root = commented(youToken, "내 댓글", null);

		mockMvc.perform(put("/api/comments/{id}", root)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + meToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\": \"남이 고침\"}"))
				.andExpect(status().isForbidden());
		remove(meToken, root).andExpect(status().isForbidden());
		mockMvc.perform(put("/api/comments/{id}", root)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + youToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\": \"내가 고침\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").value("내가 고침"));
	}

	@Test
	void reviewListShowsCommentCount() throws Exception {
		long root = commented(youToken, "하나", null);
		commented(meToken, "둘", root);
		long third = commented(youToken, "셋", null);
		remove(youToken, third);

		clearPersistenceContext();
		mockMvc.perform(get("/api/restaurants/{id}/reviews", restaurantId))
				.andExpect(jsonPath("$.content[0].commentCount").value(2));
	}

	@Test
	void commentingDoesNotMarkReviewAsEdited() throws Exception {
		clearPersistenceContext();
		jdbc.update("UPDATE review SET updated_at = '2026-01-01 12:00:00' WHERE id = ?", reviewId);

		long id = commented(youToken, "댓글", null);
		remove(youToken, id);

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT updated_at FROM review WHERE id = ?", String.class, reviewId))
				.startsWith("2026-01-01");
	}

	@Test
	void withdrawingRemovesUnapprovedReviewsAndTheirReceipts() throws Exception {
		// 탈퇴한 회원의 승인 대기 리뷰가 영수증과 함께 영영 남지 않게 한다(승인된 리뷰는 "탈퇴한 회원"으로 남는다).
		long pending = writtenReview(youToken, restaurantId, reviewJson(4, "대기 중", today(), "[]"));
		long approved = writtenReview(youToken, restaurantId, reviewJson(4, "승인됨", today(), "[]"));
		approveReview(approved);

		mockMvc.perform(delete("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + youToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"password\": \"password1\"}"));

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT deleted_at FROM review WHERE id = ?", Object.class, pending)).isNotNull();
		assertThat(jdbc.queryForObject("SELECT receipt_image_id FROM review WHERE id = ?", Long.class, pending)).isNull();
		assertThat(jdbc.queryForObject("SELECT deleted_at FROM review WHERE id = ?", Object.class, approved)).isNull();
	}

	@Test
	void unpublishedReviewHasNoComments() throws Exception {
		long pending = writtenReview(meToken, restaurantId, reviewJson(4, "대기", today(), "[]"));

		comment(youToken, pending, "댓글", null).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/reviews/{id}/comments", pending)).andExpect(status().isNotFound());
	}

	@Test
	void invalidContentIs400AndWritingNeedsLogin() throws Exception {
		comment(youToken, reviewId, " ", null).andExpect(status().isBadRequest());
		comment(youToken, reviewId, "가".repeat(1001), null).andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/reviews/{id}/comments", reviewId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\": \"익명\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void reviewOfHiddenRestaurantTakesNoComments() throws Exception {
		jdbc.update("UPDATE restaurant SET hidden = TRUE WHERE id = ?", restaurantId);
		clearPersistenceContext();

		comment(youToken, reviewId, "가 봐야겠어요", null)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
		list().andExpect(status().isNotFound());
	}

}
