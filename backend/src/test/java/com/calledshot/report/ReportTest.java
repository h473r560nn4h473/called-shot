package com.calledshot.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class ReportTest extends IntegrationTest {

	private long ownerId;
	private String ownerToken;
	private final List<String> reporters = new ArrayList<>();
	private long restaurantId;
	private long reviewId;
	private long postId;
	private long commentId;
	private long menuId;

	@BeforeEach
	void setUp() throws Exception {
		ownerId = signUp("me@calledshot.test", "별지기");
		ownerToken = accessTokenFor("me@calledshot.test");
		for (int i = 1; i <= 5; i++) {
			reporters.add(tokenOf(insertUser("신고자" + i)));
		}
		restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		menuId = insertMenu(restaurantId, "김치찌개", 9000);
		reviewId = writtenReview(ownerToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		approveReview(reviewId);
		postId = idOf(mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"추천해 주세요\", \"contentHtml\": \"<p>본문</p>\"}")));
		commentId = idOf(mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"제 글이에요\"}")));
		clearPersistenceContext();
	}

	private static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private ResultActions report(String token, String targetType, long targetId, String reason, String detail)
			throws Exception {
		String detailJson = detail == null ? "null" : "\"" + detail + "\"";
		return mockMvc.perform(post("/api/reports")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"targetType\": \"%s\", \"targetId\": %d, \"reason\": \"%s\", \"detail\": %s}"
						.formatted(targetType, targetId, reason, detailJson)));
	}

	private ResultActions report(String token, String targetType, long targetId) throws Exception {
		return report(token, targetType, targetId, "SPAM", null);
	}

	private void reportByAll(String targetType, long targetId, int count) throws Exception {
		for (int i = 0; i < count; i++) {
			report(reporters.get(i), targetType, targetId).andExpect(status().isCreated());
		}
		clearPersistenceContext();
	}

	@Test
	void reportsEachKindOfContent() throws Exception {
		report(reporters.get(0), "REVIEW", reviewId).andExpect(status().isCreated()).andExpect(jsonPath("$.id").exists());
		report(reporters.get(0), "POST", postId).andExpect(status().isCreated());
		report(reporters.get(0), "COMMENT", commentId).andExpect(status().isCreated());
		report(reporters.get(0), "MENU", menuId).andExpect(status().isCreated());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM report WHERE status = 'PENDING'", Integer.class))
				.isEqualTo(4);
	}

	@Test
	void cannotReportOwnContent() throws Exception {
		report(ownerToken, "POST", postId)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("CANNOT_REPORT_OWN"));
		jdbc.update("UPDATE menu SET created_by = ? WHERE id = ?", ownerId, menuId);
		clearPersistenceContext();
		report(ownerToken, "MENU", menuId).andExpect(jsonPath("$.code").value("CANNOT_REPORT_OWN"));
	}

	@Test
	void sameMemberReportsOnce() throws Exception {
		report(reporters.get(0), "POST", postId).andExpect(status().isCreated());
		report(reporters.get(0), "POST", postId, "ABUSE", null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ALREADY_REPORTED"));
	}

	@Test
	void onlyPublicContentCanBeReported() throws Exception {
		long pending = writtenReview(ownerToken, restaurantId, reviewJson(4, "대기 중", today(), "[]"));
		report(reporters.get(0), "REVIEW", pending).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
		long hiddenMenu = insertMenu(restaurantId, "숨긴메뉴", 1000, true, false);
		report(reporters.get(0), "MENU", hiddenMenu).andExpect(jsonPath("$.code").value("MENU_NOT_FOUND"));
		report(reporters.get(0), "COMMENT", 999_999).andExpect(jsonPath("$.code").value("COMMENT_NOT_FOUND"));
		mockMvc.perform(delete("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken));
		clearPersistenceContext();
		report(reporters.get(0), "POST", postId).andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
	}

	@Test
	void otherReasonNeedsDetail() throws Exception {
		report(reporters.get(0), "POST", postId, "OTHER", " ")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		report(reporters.get(0), "POST", postId, "OTHER", "광고 링크가 있어요").andExpect(status().isCreated());
	}

	@Test
	void reportNeedsLogin() throws Exception {
		mockMvc.perform(post("/api/reports").contentType(MediaType.APPLICATION_JSON)
						.content("{\"targetType\": \"POST\", \"targetId\": %d, \"reason\": \"SPAM\"}".formatted(postId)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void unknownReasonIs400() throws Exception {
		report(reporters.get(0), "POST", postId, "BORING", null).andExpect(status().isBadRequest());
	}

	@Test
	void fifthReportHidesPostAndKeepsReportsPending() throws Exception {
		reportByAll("POST", postId, 4);
		mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isOk());

		report(reporters.get(4), "POST", postId).andExpect(status().isCreated());
		clearPersistenceContext();

		mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/posts")).andExpect(jsonPath("$.posts.content.length()").value(0));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM report WHERE target_type = 'POST' AND status = 'PENDING'",
				Integer.class)).isEqualTo(5);
	}

	@Test
	void hiddenCommentLeavesCommentCountAndKeepsEditTime() throws Exception {
		jdbc.update("UPDATE comment SET updated_at = '2026-01-01 12:00:00' WHERE id = ?", commentId);
		jdbc.update("UPDATE post SET updated_at = '2026-01-01 12:00:00' WHERE id = ?", postId);

		reportByAll("COMMENT", commentId, 5);

		assertThat(jdbc.queryForObject("SELECT hidden FROM comment WHERE id = ?", Boolean.class, commentId)).isTrue();
		assertThat(jdbc.queryForObject("SELECT comment_count FROM post WHERE id = ?", Integer.class, postId)).isZero();
		assertThat(jdbc.queryForObject("SELECT updated_at FROM comment WHERE id = ?", String.class, commentId))
				.startsWith("2026-01-01");
		assertThat(jdbc.queryForObject("SELECT updated_at FROM post WHERE id = ?", String.class, postId))
				.startsWith("2026-01-01");
		mockMvc.perform(get("/api/posts/{id}/comments", postId)).andExpect(jsonPath("$.content.length()").value(0));
	}

	@Test
	void hiddenReviewLeavesRestaurantReviews() throws Exception {
		jdbc.update("UPDATE review SET updated_at = '2026-01-01 12:00:00' WHERE id = ?", reviewId);

		reportByAll("REVIEW", reviewId, 5);

		mockMvc.perform(get("/api/restaurants/{id}/reviews", restaurantId))
				.andExpect(jsonPath("$.content.length()").value(0));
		assertThat(jdbc.queryForObject("SELECT updated_at FROM review WHERE id = ?", String.class, reviewId))
				.startsWith("2026-01-01");
	}

	@Test
	void hiddenMenuLeavesRestaurantMenus() throws Exception {
		reportByAll("MENU", menuId, 5);

		mockMvc.perform(get("/api/restaurants/{id}", restaurantId))
				.andExpect(jsonPath("$.menus.length()").value(0));
	}

}
