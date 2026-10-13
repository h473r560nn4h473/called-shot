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

class AdminReportTest extends IntegrationTest {

	private long adminId;
	private String adminToken;
	private String ownerToken;
	private final List<String> reporters = new ArrayList<>();
	private long postId;
	private long commentId;

	@BeforeEach
	void setUp() throws Exception {
		adminId = signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		ownerToken = tokenOf(insertUser("글쓴이"));
		for (int i = 1; i <= 6; i++) {
			reporters.add(tokenOf(insertUser("신고자" + i)));
		}
		postId = idOf(mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"광고 같은 글\", \"contentHtml\": \"<p>본문</p>\"}")));
		commentId = idOf(mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"거친 댓글\"}")));
		clearPersistenceContext();
	}

	private static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private void reportBy(int from, int to, String targetType, long targetId, String reason) throws Exception {
		for (int i = from; i < to; i++) {
			mockMvc.perform(post("/api/reports")
							.header(HttpHeaders.AUTHORIZATION, "Bearer " + reporters.get(i))
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"targetType\": \"%s\", \"targetId\": %d, \"reason\": \"%s\"}"
									.formatted(targetType, targetId, reason)))
					.andExpect(status().isCreated());
		}
		clearPersistenceContext();
	}

	private ResultActions handle(String action, String targetType, long targetId) throws Exception {
		ResultActions result = mockMvc.perform(post("/api/admin/reports/{type}/{id}/{action}", targetType, targetId,
				action).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken));
		clearPersistenceContext();
		return result;
	}

	private int commentCount() {
		return jdbc.queryForObject("SELECT comment_count FROM post WHERE id = ?", Integer.class, postId);
	}

	@Test
	void listsPendingTargetsMostReportedFirst() throws Exception {
		reportBy(0, 2, "POST", postId, "SPAM");
		reportBy(0, 3, "COMMENT", commentId, "ABUSE");

		mockMvc.perform(get("/api/admin/reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].targetType").value("COMMENT"))
				.andExpect(jsonPath("$.content[0].targetId").value(commentId))
				.andExpect(jsonPath("$.content[0].reportCount").value(3))
				.andExpect(jsonPath("$.content[0].preview").value("거친 댓글"))
				.andExpect(jsonPath("$.content[0].targetHidden").value(false))
				.andExpect(jsonPath("$.content[1].targetType").value("POST"))
				.andExpect(jsonPath("$.content[1].reportCount").value(2))
				.andExpect(jsonPath("$.content[1].preview").value("광고 같은 글"));
	}

	@Test
	void detailListsPendingReports() throws Exception {
		reportBy(0, 2, "POST", postId, "SPAM");

		mockMvc.perform(get("/api/admin/reports/POST/{id}", postId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.preview").value("광고 같은 글"))
				.andExpect(jsonPath("$.reports.length()").value(2))
				.andExpect(jsonPath("$.reports[0].reporter.nickname").value("신고자1"))
				.andExpect(jsonPath("$.reports[0].reason").value("SPAM"));
	}

	@Test
	void resolveHidesTargetAndClosesReports() throws Exception {
		reportBy(0, 2, "POST", postId, "SPAM");

		handle("resolve", "POST", postId).andExpect(status().isNoContent());

		mockMvc.perform(get("/api/posts/{id}", postId)).andExpect(status().isNotFound());
		assertThat(jdbc.queryForList("SELECT status FROM report WHERE target_type = 'POST' AND target_id = ?", String.class, postId))
				.containsOnly("RESOLVED");
		assertThat(jdbc.queryForList("SELECT handled_by FROM report WHERE target_type = 'POST' AND target_id = ?", Long.class, postId))
				.containsOnly(adminId);
		mockMvc.perform(get("/api/admin/reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void rejectBringsBackAutoHiddenComment() throws Exception {
		reportBy(0, 5, "COMMENT", commentId, "ABUSE");
		assertThat(commentCount()).isZero();

		handle("reject", "COMMENT", commentId).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT hidden FROM comment WHERE id = ?", Boolean.class, commentId)).isFalse();
		assertThat(commentCount()).isEqualTo(1);
		assertThat(jdbc.queryForList("SELECT status FROM report WHERE target_type = 'COMMENT' AND target_id = ?", String.class, commentId))
				.containsOnly("REJECTED");
	}

	@Test
	void rejectKeepsHidingThatReportsDidNotCause() throws Exception {
		reportBy(0, 2, "POST", postId, "SPAM");
		jdbc.update("UPDATE post SET hidden = TRUE WHERE id = ?", postId);

		handle("reject", "POST", postId).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT hidden FROM post WHERE id = ?", Boolean.class, postId)).isTrue();
	}

	@Test
	void handlingWithoutPendingReportsIs404() throws Exception {
		reportBy(0, 1, "POST", postId, "SPAM");
		handle("resolve", "POST", postId).andExpect(status().isNoContent());

		handle("resolve", "POST", postId).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
		handle("reject", "POST", postId).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
		mockMvc.perform(get("/api/admin/reports/POST/{id}", postId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
	}

	@Test
	void reportsAfterRejectionCountAgainFromZero() throws Exception {
		reportBy(0, 5, "COMMENT", commentId, "ABUSE");
		handle("reject", "COMMENT", commentId);

		reportBy(5, 6, "COMMENT", commentId, "ABUSE");

		assertThat(jdbc.queryForObject("SELECT hidden FROM comment WHERE id = ?", Boolean.class, commentId)).isFalse();
		mockMvc.perform(get("/api/admin/reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.content[0].reportCount").value(1));
	}

	@Test
	void resolvingDeletedTargetJustClosesReports() throws Exception {
		reportBy(0, 1, "POST", postId, "SPAM");
		mockMvc.perform(delete("/api/posts/{id}", postId).header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken));
		clearPersistenceContext();

		handle("resolve", "POST", postId).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT hidden FROM post WHERE id = ?", Boolean.class, postId)).isFalse();
		assertThat(jdbc.queryForObject("SELECT status FROM report WHERE target_type = 'POST' AND target_id = ?", String.class, postId))
				.isEqualTo("RESOLVED");
	}

	@Test
	void membersCannotHandleReports() throws Exception {
		mockMvc.perform(get("/api/admin/reports").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/admin/reports/POST/{id}/resolve", postId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
				.andExpect(status().isForbidden());
	}

}
