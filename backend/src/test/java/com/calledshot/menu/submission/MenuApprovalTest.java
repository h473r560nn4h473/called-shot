package com.calledshot.menu.submission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class MenuApprovalTest extends IntegrationTest {

	private static final String TWO_ITEMS = "[{\"name\": \"김치찌개\", \"price\": 9000}, {\"name\": \"제육볶음\", \"price\": 10000}]";

	private long restaurantId;
	private long memberId;
	private String memberToken;
	private String adminToken;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		memberId = signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
	}

	private List<Long> itemIds(long submissionId) {
		return jdbc.queryForList("SELECT id FROM menu_submission_item WHERE submission_id = ? ORDER BY sort_order",
				Long.class, submissionId);
	}

	private ResultActions review(String token, long submissionId, List<Long> approvedItemIds, String rejectReason)
			throws Exception {
		String reason = rejectReason == null ? "null" : "\"" + rejectReason + "\"";
		return mockMvc.perform(post("/api/admin/menu-submissions/{id}/review", submissionId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"approvedItemIds\": %s, \"rejectReason\": %s}".formatted(approvedItemIds, reason)));
	}

	private List<String> publicMenuNames() throws Exception {
		String body = mockMvc.perform(get("/api/restaurants/{id}", restaurantId))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.menus[*].name");
	}

	@Test
	void approvedItemsBecomePublicMenus() throws Exception {
		long id = submittedMenus(memberToken, restaurantId, TWO_ITEMS);

		review(adminToken, id, itemIds(id), null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.items[0].status").value("APPROVED"));

		clearPersistenceContext();
		assertThat(publicMenuNames()).containsExactly("김치찌개", "제육볶음");
		assertThat(jdbc.queryForList("SELECT DISTINCT created_by FROM menu", Long.class)).containsExactly(memberId);
	}

	@Test
	void partialApprovalNeedsReason() throws Exception {
		long id = submittedMenus(memberToken, restaurantId, TWO_ITEMS);
		List<Long> items = itemIds(id);

		review(adminToken, id, List.of(items.get(0)), null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("REJECT_REASON_REQUIRED"));

		review(adminToken, id, List.of(items.get(0)), "사진에서 보이지 않음")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.rejectReason").value("사진에서 보이지 않음"))
				.andExpect(jsonPath("$.items[1].status").value("REJECTED"));
		clearPersistenceContext();
		assertThat(publicMenuNames()).containsExactly("김치찌개");
	}

	@Test
	void approvingHiddenMenuAgainShowsIt() throws Exception {
		long hidden = insertMenu(restaurantId, "김치찌개", 8000, true, false);
		long id = submittedMenus(memberToken, restaurantId, "[{\"name\": \"김치찌개\", \"price\": 9000}]");

		review(adminToken, id, itemIds(id), null).andExpect(status().isOk());

		clearPersistenceContext();
		assertThat(publicMenuNames()).containsExactly("김치찌개");
		assertThat(jdbc.queryForObject("SELECT price FROM menu WHERE id = ?", Integer.class, hidden)).isEqualTo(9000);
	}

	@Test
	void approvingHiddenMenuAgainClosesItsPendingReports() throws Exception {
		long hidden = insertMenu(restaurantId, "김치찌개", 8000, true, false);
		jdbc.update("INSERT INTO report (target_type, target_id, reporter_id, reason, status, created_at, updated_at)"
				+ " VALUES ('MENU', ?, ?, 'OTHER', 'PENDING', NOW(6), NOW(6))", hidden, insertUser("신고한이"));
		long id = submittedMenus(memberToken, restaurantId, "[{\"name\": \"김치찌개\", \"price\": 9000}]");

		review(adminToken, id, itemIds(id), null).andExpect(status().isOk());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT status FROM report WHERE target_id = ?", String.class, hidden))
				.isEqualTo("REJECTED");
	}

	@Test
	void sameNameOnlyUpdatesPrice() throws Exception {
		long existing = insertMenu(restaurantId, "김치찌개", 8000);
		long id = submittedMenus(memberToken, restaurantId, "[{\"name\": \"김치 찌개\", \"price\": 9000}]");

		review(adminToken, id, itemIds(id), null).andExpect(status().isOk());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu", Integer.class)).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT price FROM menu WHERE id = ?", Integer.class, existing)).isEqualTo(9000);
		assertThat(jdbc.queryForObject("SELECT menu_id FROM menu_submission_item", Long.class)).isEqualTo(existing);
	}

	@Test
	void sameNameWithoutPriceKeepsPrice() throws Exception {
		long existing = insertMenu(restaurantId, "Pasta", 15000);
		long id = submittedMenus(memberToken, restaurantId, "[{\"name\": \"pasta\"}]");

		review(adminToken, id, itemIds(id), null).andExpect(status().isOk());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT price FROM menu WHERE id = ?", Integer.class, existing)).isEqualTo(15000);
	}

	@Test
	void allRejectedDeletesPhoto() throws Exception {
		long id = submittedMenus(memberToken, restaurantId, TWO_ITEMS);

		review(adminToken, id, List.of(), "메뉴판 사진이 아님")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"))
				.andExpect(jsonPath("$.photoUrl").doesNotExist());

		clearPersistenceContext();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM image WHERE purpose = 'MENU_BOARD'", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu", Integer.class)).isZero();
	}

	@Test
	void reviewedSubmissionCannotChangeAgain() throws Exception {
		long id = submittedMenus(memberToken, restaurantId, TWO_ITEMS);
		review(adminToken, id, itemIds(id), null);

		review(adminToken, id, itemIds(id), null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MENU_SUBMISSION_NOT_PENDING"));
		mockMvc.perform(put("/api/menu-submissions/{id}", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"items\": [{\"name\": \"된장찌개\"}]}"))
				.andExpect(status().isConflict());
	}

	@Test
	void itemOfAnotherSubmissionIs400() throws Exception {
		long id = submittedMenus(memberToken, restaurantId, TWO_ITEMS);

		review(adminToken, id, List.of(999_999L), "x").andExpect(status().isBadRequest());
	}

	@Test
	void membersCannotUseAdminApi() throws Exception {
		long id = submittedMenus(memberToken, restaurantId, TWO_ITEMS);

		review(memberToken, id, itemIds(id), null).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/menu-submissions").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/menu-submissions")).andExpect(status().isUnauthorized());
	}

	@Test
	void adminSeesPendingQueueOldestFirst() throws Exception {
		long first = submittedMenus(memberToken, restaurantId, "[{\"name\": \"첫째\"}]");
		long second = submittedMenus(memberToken, restaurantId, "[{\"name\": \"둘째\"}]");
		review(adminToken, second, itemIds(second), null);

		mockMvc.perform(get("/api/admin/menu-submissions").param("status", "PENDING")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(first))
				.andExpect(jsonPath("$.content[0].submitterNickname").value("별지기"))
				.andExpect(jsonPath("$.content[0].photoUrl").isString());
	}

}
