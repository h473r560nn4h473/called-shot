package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

class MemberManagementTest extends IntegrationTest {

	private long adminId;
	private String adminToken;
	private long memberId;
	private String memberToken;

	@BeforeEach
	void setUp() throws Exception {
		adminId = signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		memberId = signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
	}

	private ResultActions suspend(long userId, String body) throws Exception {
		ResultActions result = mockMvc.perform(post("/api/admin/users/{id}/suspend", userId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
		clearPersistenceContext();
		return result;
	}

	private ResultActions me(String token) throws Exception {
		return mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	@Test
	void suspensionStopsExistingTokenAtOnce() throws Exception {
		me(memberToken).andExpect(status().isOk());

		suspend(memberId, "{\"days\": 7, \"reason\": \"도배\"}").andExpect(status().isNoContent());

		me(memberToken).andExpect(status().isUnauthorized());
		// 공개 API 는 비회원으로 그대로 볼 수 있다
		mockMvc.perform(get("/api/posts").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isOk());
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, memberId))
				.isEqualTo("SUSPENDED");
		assertThat(jdbc.queryForObject("SELECT suspended_until FROM users WHERE id = ?", LocalDateTime.class,
				memberId)).isEqualTo(LocalDateTime.now(clock).plusDays(7).truncatedTo(ChronoUnit.MICROS));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?", Integer.class,
				memberId)).isZero();
	}

	@Test
	void indefiniteSuspensionBlocksLogin() throws Exception {
		suspend(memberId, "{\"days\": null, \"reason\": \"욕설\"}").andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT suspended_until FROM users WHERE id = ?", LocalDateTime.class,
				memberId)).isNull();
		login("me@calledshot.test", "password1")
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
	}

	@Test
	void unsuspendRestoresAccess() throws Exception {
		suspend(memberId, "{\"days\": 7, \"reason\": \"도배\"}");

		mockMvc.perform(post("/api/admin/users/{id}/unsuspend", memberId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());
		clearPersistenceContext();

		me(memberToken).andExpect(status().isOk());
		mockMvc.perform(post("/api/admin/users/{id}/unsuspend", memberId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("USER_NOT_SUSPENDED"));
	}

	@Test
	void suspensionAndReleaseAreLogged() throws Exception {
		suspend(memberId, "{\"days\": 3, \"reason\": \"도배\"}");
		mockMvc.perform(post("/api/admin/users/{id}/unsuspend", memberId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken));
		clearPersistenceContext();

		mockMvc.perform(get("/api/admin/action-logs?targetType=USER&targetId=" + memberId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.content[0].action").value("UNSUSPEND"))
				.andExpect(jsonPath("$.content[1].action").value("SUSPEND"))
				.andExpect(jsonPath("$.content[1].memo").value("도배"));
	}

	@Test
	void adminsCannotBeSuspended() throws Exception {
		suspend(adminId, "{\"days\": 7, \"reason\": \"실수\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("CANNOT_SUSPEND_ADMIN"));
	}

	@Test
	void missingOrWithdrawnMemberIs404() throws Exception {
		suspend(999_999, "{\"days\": 7, \"reason\": \"도배\"}").andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
		jdbc.update("UPDATE users SET status = 'WITHDRAWN' WHERE id = ?", memberId);
		clearPersistenceContext();
		suspend(memberId, "{\"days\": 7, \"reason\": \"도배\"}").andExpect(status().isNotFound());
	}

	@Test
	void suspendRequestIsValidated() throws Exception {
		suspend(memberId, "{\"days\": 0, \"reason\": \"도배\"}").andExpect(status().isBadRequest());
		suspend(memberId, "{\"days\": 366, \"reason\": \"도배\"}").andExpect(status().isBadRequest());
		suspend(memberId, "{\"days\": 7, \"reason\": \" \"}").andExpect(status().isBadRequest());
	}

	@Test
	void searchesMembersByNicknameOrEmailAndStatus() throws Exception {
		insertUser("별게");
		suspend(memberId, "{\"days\": 7, \"reason\": \"도배\"}");

		mockMvc.perform(get("/api/admin/users").param("q", "별")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2));
		mockMvc.perform(get("/api/admin/users").param("q", "me@calledshot")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].nickname").value("별지기"))
				.andExpect(jsonPath("$.content[0].status").value("SUSPENDED"));
		mockMvc.perform(get("/api/admin/users").param("status", "SUSPENDED")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.totalElements").value(1));
		mockMvc.perform(get("/api/admin/users").param("q", "100%")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void withdrawnMemberTokenStopsWorking() throws Exception {
		me(memberToken).andExpect(status().isOk());
		mockMvc.perform(delete("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"password\": \"password1\"}"))
				.andExpect(status().isNoContent());
		clearPersistenceContext();

		mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void membersCannotManageMembers() throws Exception {
		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
				.andExpect(status().isForbidden());
	}

}
