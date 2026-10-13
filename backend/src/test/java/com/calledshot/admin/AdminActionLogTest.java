package com.calledshot.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class AdminActionLogTest extends IntegrationTest {

	private long adminId;
	private String adminToken;
	private String memberToken;
	private long restaurantId;

	@BeforeEach
	void setUp() throws Exception {
		adminId = signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
		restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
	}

	private ResultActions logs(String query) throws Exception {
		return mockMvc.perform(get("/api/admin/action-logs" + query)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken));
	}

	private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
		ResultActions result = mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken));
		clearPersistenceContext();
		return result;
	}

	private LocalDateTime updatedAtOf(long reviewId) {
		return jdbc.queryForObject("SELECT updated_at FROM review WHERE id = ?", LocalDateTime.class, reviewId);
	}

	@Test
	void reviewDecisionsAreLogged() throws Exception {
		long approved = writtenReview(memberToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		long rejected = writtenReview(memberToken, restaurantId, reviewJson(1, "별로", today(), "[]"));
		clearPersistenceContext();

		asAdmin(post("/api/admin/reviews/{id}/approve", approved).contentType(MediaType.APPLICATION_JSON)
				.content("{\"updatedAt\": \"%s\"}".formatted(updatedAtOf(approved))))
				.andExpect(status().isOk());
		asAdmin(post("/api/admin/reviews/{id}/reject", rejected).contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"영수증이 흐려요\", \"updatedAt\": \"%s\"}".formatted(updatedAtOf(rejected))))
				.andExpect(status().isOk());

		logs("")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].action").value("REJECT_REVIEW"))
				.andExpect(jsonPath("$.content[0].targetType").value("REVIEW"))
				.andExpect(jsonPath("$.content[0].targetId").value(rejected))
				.andExpect(jsonPath("$.content[0].memo").value("영수증이 흐려요"))
				.andExpect(jsonPath("$.content[0].admin.nickname").value("관리자"))
				.andExpect(jsonPath("$.content[1].action").value("APPROVE_REVIEW"))
				.andExpect(jsonPath("$.content[1].targetId").value(approved));
	}

	@Test
	void menuActionsAreLogged() throws Exception {
		long submissionId = submittedMenus(memberToken, restaurantId, "[{\"name\": \"김치찌개\", \"price\": 9000}]");
		approveAllMenus(adminToken, submissionId).andExpect(status().isOk());
		clearPersistenceContext();
		long menuId = jdbc.queryForObject("SELECT id FROM menu WHERE restaurant_id = ?", Long.class, restaurantId);

		asAdmin(put("/api/admin/menus/{id}", menuId).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": \"김치찌개\", \"price\": 9500}")).andExpect(status().isOk());
		asAdmin(delete("/api/admin/menu-submissions/{id}/photo", submissionId)).andExpect(status().isNoContent());
		asAdmin(delete("/api/admin/menus/{id}", menuId)).andExpect(status().isNoContent());

		logs("")
				.andExpect(jsonPath("$.totalElements").value(4))
				.andExpect(jsonPath("$.content[0].action").value("DELETE"))
				.andExpect(jsonPath("$.content[0].targetType").value("MENU"))
				.andExpect(jsonPath("$.content[1].action").value("REMOVE_MENU_PHOTO"))
				.andExpect(jsonPath("$.content[1].targetType").value("MENU_SUBMISSION"))
				.andExpect(jsonPath("$.content[2].action").value("UPDATE_MENU"))
				.andExpect(jsonPath("$.content[2].targetId").value(menuId))
				.andExpect(jsonPath("$.content[3].action").value("APPROVE_MENU_SUBMISSION"))
				.andExpect(jsonPath("$.content[3].targetId").value(submissionId));
	}

	@Test
	void reportDecisionsAreLogged() throws Exception {
		String body = mockMvc.perform(post("/api/posts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\": \"광고\", \"contentHtml\": \"<p>본문</p>\"}"))
				.andReturn().getResponse().getContentAsString();
		long postId = ((Number) JsonPath.read(body, "$.id")).longValue();
		mockMvc.perform(post("/api/reports")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOf(insertUser("신고자")))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"targetType\": \"POST\", \"targetId\": %d, \"reason\": \"SPAM\"}".formatted(postId)));
		clearPersistenceContext();

		asAdmin(post("/api/admin/reports/POST/{id}/resolve", postId)).andExpect(status().isNoContent());

		logs("")
				.andExpect(jsonPath("$.content[0].action").value("RESOLVE_REPORT"))
				.andExpect(jsonPath("$.content[0].targetType").value("POST"))
				.andExpect(jsonPath("$.content[0].targetId").value(postId));
	}

	@Test
	void filtersByActionAndTarget() throws Exception {
		long first = writtenReview(memberToken, restaurantId, reviewJson(5, "하나", today(), "[]"));
		long second = writtenReview(memberToken, restaurantId, reviewJson(4, "둘", today(), "[]"));
		clearPersistenceContext();
		asAdmin(post("/api/admin/reviews/{id}/approve", first).contentType(MediaType.APPLICATION_JSON)
				.content("{\"updatedAt\": \"%s\"}".formatted(updatedAtOf(first))));
		asAdmin(post("/api/admin/reviews/{id}/reject", second).contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"흐림\", \"updatedAt\": \"%s\"}".formatted(updatedAtOf(second))));

		logs("?action=APPROVE_REVIEW")
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].targetId").value(first));
		logs("?targetType=REVIEW&targetId=" + second)
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].action").value("REJECT_REVIEW"));
		logs("?adminId=" + adminId).andExpect(jsonPath("$.totalElements").value(2));
	}

	@Test
	void failedActionLeavesNoLog() throws Exception {
		long reviewId = writtenReview(memberToken, restaurantId, reviewJson(5, "맛있어요", today(), "[]"));
		clearPersistenceContext();

		asAdmin(post("/api/admin/reviews/{id}/approve", reviewId).contentType(MediaType.APPLICATION_JSON)
				.content("{\"updatedAt\": \"2020-01-01T00:00:00\"}"))
				.andExpect(status().isConflict());

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM admin_action_log", Integer.class)).isZero();
	}

	@Test
	void membersCannotReadLogs() throws Exception {
		mockMvc.perform(get("/api/admin/action-logs").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isForbidden());
	}

}
