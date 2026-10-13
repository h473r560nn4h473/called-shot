package com.calledshot.admin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/** 날짜는 서비스 시계(서울)의 오늘 기준. 오늘을 포함해 days 일. */
class DashboardTest extends IntegrationTest {

	private String adminToken;
	private String memberToken;
	private LocalDate today;

	@BeforeEach
	void setUp() throws Exception {
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
		today = LocalDateTime.now(clock).toLocalDate();
	}

	private ResultActions dashboard(String query) throws Exception {
		clearPersistenceContext();
		return mockMvc.perform(get("/api/admin/dashboard" + query)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken));
	}

	private void insertSignup(LocalDateTime at) {
		long id = insertUser("가입" + at.hashCode());
		jdbc.update("UPDATE users SET created_at = ? WHERE id = ?", at, id);
	}

	private void insertPick(long restaurantId, Long menuId, LocalDateTime at) {
		jdbc.update("INSERT INTO pick_log (restaurant_id, menu_id, radius_m, created_at) VALUES (?, ?, 500, ?)",
				restaurantId, menuId, at);
	}

	@Test
	void dailySignupsCoverSeoulDaysWithZeroFilled() throws Exception {
		insertSignup(today.atStartOfDay());
		insertSignup(today.minusDays(1).atTime(23, 59, 59));
		insertSignup(today.minusDays(6).atStartOfDay());
		insertSignup(today.minusDays(7).atTime(23, 59, 59));

		dashboard("?days=7")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.days").value(7))
				.andExpect(jsonPath("$.dailySignups.length()").value(7))
				.andExpect(jsonPath("$.dailySignups[0].date").value(today.minusDays(6).toString()))
				.andExpect(jsonPath("$.dailySignups[0].count").value(1))
				.andExpect(jsonPath("$.dailySignups[1].count").value(0))
				.andExpect(jsonPath("$.dailySignups[5].count").value(1))
				.andExpect(jsonPath("$.dailySignups[6].date").value(today.toString()))
				// 오늘: 관리자·회원 가입 + 자정 가입
				.andExpect(jsonPath("$.dailySignups[6].count").value(3));
		dashboard("?days=30").andExpect(jsonPath("$.dailySignups.length()").value(30));
	}

	@Test
	void topPickedRestaurantsAndMenusInPeriod() throws Exception {
		long sora = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		long godung = insertRestaurant("1002", "고둥분식", "음식 › 기타 간이 › 김밥/만두/분식", 37.5665, 126.9781);
		long stew = insertMenu(sora, "김치찌개", 9000);
		LocalDateTime noon = today.atTime(12, 0);
		insertPick(sora, stew, noon);
		insertPick(sora, stew, noon);
		insertPick(sora, null, noon);
		insertPick(godung, null, noon);
		insertPick(godung, null, today.minusDays(10).atTime(12, 0));
		insertPick(godung, null, today.minusDays(10).atTime(12, 0));
		insertPick(godung, null, today.minusDays(10).atTime(12, 0));

		dashboard("")
				.andExpect(jsonPath("$.days").value(7))
				.andExpect(jsonPath("$.dailyPicks[6].count").value(4))
				.andExpect(jsonPath("$.topRestaurants[0].name").value("별식당"))
				.andExpect(jsonPath("$.topRestaurants[0].pickCount").value(3))
				.andExpect(jsonPath("$.topRestaurants[1].name").value("고둥분식"))
				.andExpect(jsonPath("$.topRestaurants[1].pickCount").value(1))
				.andExpect(jsonPath("$.topMenus.length()").value(1))
				.andExpect(jsonPath("$.topMenus[0].name").value("김치찌개"))
				.andExpect(jsonPath("$.topMenus[0].restaurantName").value("별식당"))
				.andExpect(jsonPath("$.topMenus[0].pickCount").value(2));
		dashboard("?days=30").andExpect(jsonPath("$.topRestaurants[0].name").value("고둥분식"));
	}

	@Test
	void countsWaitingWorkAndContent() throws Exception {
		long restaurantId = insertRestaurant("1001", "별식당", "음식 › 한식 › 백반/한정식", 37.5665, 126.9780);
		writtenReview(memberToken, restaurantId, reviewJson(5, "대기", today(), "[]"));
		long approved = writtenReview(memberToken, restaurantId, reviewJson(4, "공개", today(), "[]"));
		approveReview(approved);
		String body = mockMvc.perform(post("/api/posts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\": \"글\", \"contentHtml\": \"<p>본문</p>\"}"))
				.andReturn().getResponse().getContentAsString();
		long postId = ((Number) JsonPath.read(body, "$.id")).longValue();
		for (String reporter : new String[] {"신고자1", "신고자2"}) {
			mockMvc.perform(post("/api/reports")
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOf(insertUser(reporter)))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"targetType\": \"POST\", \"targetId\": %d, \"reason\": \"SPAM\"}".formatted(postId)));
		}

		dashboard("")
				.andExpect(jsonPath("$.pendingReviews").value(1))
				// 같은 글에 신고 두 건이어도 대상은 하나
				.andExpect(jsonPath("$.pendingReports").value(1))
				.andExpect(jsonPath("$.publicReviews").value(1))
				.andExpect(jsonPath("$.posts").value(1));
	}

	@Test
	void onlySevenOrThirtyDays() throws Exception {
		dashboard("?days=14")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void membersCannotSeeDashboard() throws Exception {
		mockMvc.perform(get("/api/admin/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isForbidden());
	}

}
