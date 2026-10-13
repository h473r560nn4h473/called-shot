package com.calledshot.menu.submission;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.calledshot.support.IntegrationTest;

class MenuSubmissionLimitTest extends IntegrationTest {

	private static final String ITEMS = "[{\"name\": \"김치찌개\", \"price\": 9000}]";

	private String memberToken;
	private String adminToken;
	private long restaurantId;

	@BeforeEach
	void setUp() throws Exception {
		restaurantId = insertRestaurant("place-1", "별식당", "음식 › 한식 › 백반/한정식", 37.5, 127.0);
		memberToken = tokenOf(insertUser("신청자"));
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
	}

	@Test
	void atMostFivePendingSubmissionsPerMember() throws Exception {
		for (int i = 0; i < 5; i++) {
			submitMenus(memberToken, restaurantId, ITEMS).andExpect(status().isCreated());
		}

		submitMenus(memberToken, restaurantId, ITEMS)
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("TOO_MANY_PENDING_SUBMISSIONS"));
	}

	@Test
	void handledSubmissionsFreeASlot() throws Exception {
		long first = submittedMenus(memberToken, restaurantId, ITEMS);
		for (int i = 0; i < 4; i++) {
			submitMenus(memberToken, restaurantId, ITEMS);
		}
		approveAllMenus(adminToken, first).andExpect(status().isOk());
		clearPersistenceContext();

		submitMenus(memberToken, restaurantId, ITEMS).andExpect(status().isCreated());
	}

	@Test
	void onlyApprovedSubmissionPhotoCanBeRemoved() throws Exception {
		long pending = submittedMenus(memberToken, restaurantId, ITEMS);
		clearPersistenceContext();

		mockMvc.perform(delete("/api/admin/menu-submissions/{id}/photo", pending)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("MENU_SUBMISSION_NOT_APPROVED"));
	}

}
