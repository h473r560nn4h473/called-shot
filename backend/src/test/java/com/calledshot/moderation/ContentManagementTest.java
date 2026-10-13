package com.calledshot.moderation;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class ContentManagementTest extends IntegrationTest {

	private String adminToken;
	private String memberToken;
	private long restaurantId;
	private long postId;
	private long commentId;

	@BeforeEach
	void setUp() throws Exception {
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
		restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		postId = idOf(mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"광고 글\", \"contentHtml\": \"<p>본문</p>\"}")));
		commentId = idOf(mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"거친 댓글\"}")));
		clearPersistenceContext();
	}

	private static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
		ResultActions result = mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken));
		clearPersistenceContext();
		return result;
	}

	private int commentCount() {
		return jdbc.queryForObject("SELECT comment_count FROM post WHERE id = ?", Integer.class, postId);
	}

	@Test
	void listsContentByTypeAndFilter() throws Exception {
		asAdmin(get("/api/admin/contents/POST"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].id").value(postId))
				.andExpect(jsonPath("$.content[0].preview").value("광고 글"))
				.andExpect(jsonPath("$.content[0].hidden").value(false))
				.andExpect(jsonPath("$.content[0].createdAt").exists());
		asAdmin(get("/api/admin/contents/POST?filter=HIDDEN")).andExpect(jsonPath("$.totalElements").value(0));

		asAdmin(post("/api/admin/contents/POST/{id}/hide", postId)).andExpect(status().isNoContent());

		asAdmin(get("/api/admin/contents/POST?filter=HIDDEN"))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].hidden").value(true));
		asAdmin(get("/api/admin/contents/COMMENT"))
				.andExpect(jsonPath("$.content[0].preview").value("거친 댓글"));
	}

	@Test
	void hideAndUnhidePostAreLogged() throws Exception {
		asAdmin(post("/api/admin/contents/POST/{id}/hide", postId)).andExpect(status().isNoContent());
		mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isNotFound());

		asAdmin(post("/api/admin/contents/POST/{id}/unhide", postId)).andExpect(status().isNoContent());
		mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isOk());

		asAdmin(get("/api/admin/action-logs?targetType=POST&targetId=" + postId))
				.andExpect(jsonPath("$.content[0].action").value("UNHIDE"))
				.andExpect(jsonPath("$.content[1].action").value("HIDE"));
	}

	@Test
	void hidingCommentTwiceChangesCountOnce() throws Exception {
		asAdmin(post("/api/admin/contents/COMMENT/{id}/hide", commentId)).andExpect(status().isNoContent());
		asAdmin(post("/api/admin/contents/COMMENT/{id}/hide", commentId)).andExpect(status().isNoContent());
		assertThat(commentCount()).isZero();

		asAdmin(post("/api/admin/contents/COMMENT/{id}/unhide", commentId));
		assertThat(commentCount()).isEqualTo(1);
	}

	@Test
	void deletingHiddenCommentKeepsCount() throws Exception {
		asAdmin(post("/api/admin/contents/COMMENT/{id}/hide", commentId));

		asAdmin(delete("/api/admin/contents/COMMENT/{id}", commentId)).andExpect(status().isNoContent());

		assertThat(commentCount()).isZero();
		assertThat(jdbc.queryForObject("SELECT deleted_at IS NOT NULL FROM comment WHERE id = ?", Boolean.class,
				commentId)).isTrue();
	}

	@Test
	void deletingVisibleCommentDropsCount() throws Exception {
		asAdmin(delete("/api/admin/contents/COMMENT/{id}", commentId)).andExpect(status().isNoContent());

		assertThat(commentCount()).isZero();
	}

	@Test
	void deletingReviewRemovesItAndItsReceipt() throws Exception {
		long reviewId = writtenReview(memberToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		approveReview(reviewId);

		asAdmin(delete("/api/admin/contents/REVIEW/{id}", reviewId)).andExpect(status().isNoContent());

		mockMvc.perform(get("/api/restaurants/{id}/reviews", restaurantId))
				.andExpect(jsonPath("$.content.length()").value(0));
		assertThat(jdbc.queryForObject("SELECT receipt_image_id FROM review WHERE id = ?", Long.class, reviewId))
				.isNull();
		asAdmin(get("/api/admin/contents/REVIEW?filter=DELETED")).andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void deletingMenuRemovesItFromRestaurant() throws Exception {
		long menuId = insertMenu(restaurantId, "김치찌개", 9000);

		asAdmin(delete("/api/admin/contents/MENU/{id}", menuId)).andExpect(status().isNoContent());

		mockMvc.perform(get("/api/restaurants/{id}", restaurantId)).andExpect(jsonPath("$.menus.length()").value(0));
	}

	@Test
	void deletedContentCannotBeHidden() throws Exception {
		asAdmin(delete("/api/admin/contents/POST/{id}", postId)).andExpect(status().isNoContent());

		asAdmin(post("/api/admin/contents/POST/{id}/hide", postId))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
	}

	private int reporterSeq;

	private void reportComment(int reporters) throws Exception {
		for (int i = 0; i < reporters; i++) {
			mockMvc.perform(post("/api/reports")
							.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOf(insertUser("신고자" + reporterSeq++)))
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"targetType\": \"COMMENT\", \"targetId\": %d, \"reason\": \"ABUSE\"}"
									.formatted(commentId)))
					.andExpect(status().isCreated());
		}
		clearPersistenceContext();
	}

	private java.util.List<String> commentReportStatuses() {
		return jdbc.queryForList("SELECT status FROM report WHERE target_type = 'COMMENT' AND target_id = ?",
				String.class, commentId);
	}

	@Test
	void unhidingAutoHiddenContentClosesItsReports() throws Exception {
		reportComment(5);
		assertThat(commentCount()).isZero();

		asAdmin(post("/api/admin/contents/COMMENT/{id}/unhide", commentId)).andExpect(status().isNoContent());

		assertThat(commentReportStatuses()).containsOnly("REJECTED");
		// 다음 신고 하나로 다시 숨겨지지 않는다
		reportComment(1);
		assertThat(jdbc.queryForObject("SELECT hidden FROM comment WHERE id = ?", Boolean.class, commentId)).isFalse();
		assertThat(commentCount()).isEqualTo(1);
	}

	@Test
	void hidingOrDeletingContentResolvesItsReports() throws Exception {
		reportComment(2);

		asAdmin(post("/api/admin/contents/COMMENT/{id}/hide", commentId)).andExpect(status().isNoContent());

		assertThat(commentReportStatuses()).containsOnly("RESOLVED");
		asAdmin(get("/api/admin/reports")).andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void noticesCannotBeReported() throws Exception {
		long noticeId = idOf(mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\": \"NOTICE\", \"title\": \"공지\", \"contentHtml\": \"<p>공지</p>\"}")));
		clearPersistenceContext();

		mockMvc.perform(post("/api/reports")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"targetType\": \"POST\", \"targetId\": %d, \"reason\": \"SPAM\"}".formatted(noticeId)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("NOT_REPORTABLE"));
	}

	@Test
	void unknownTypeIs400AndMembersAre403() throws Exception {
		asAdmin(get("/api/admin/contents/USER")).andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/admin/contents/POST").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isForbidden());
	}

}
