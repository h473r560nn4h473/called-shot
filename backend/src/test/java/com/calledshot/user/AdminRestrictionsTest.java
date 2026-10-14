package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import com.calledshot.support.IntegrationTest;

/** 관리자는 공지·공지 아래 답신·관리만 한다. 회원 활동과 계정 변경은 막는다. */
class AdminRestrictionsTest extends IntegrationTest {

	private String adminToken;
	private String memberToken;

	@BeforeEach
	void setUp() throws Exception {
		signUpAdmin("admin@calledshot.test", "관리자");
		adminToken = accessTokenFor("admin@calledshot.test");
		signUp("me@calledshot.test", "별지기");
		memberToken = accessTokenFor("me@calledshot.test");
	}

	private ResultActions writePost(String token, String type) throws Exception {
		return mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\": \"%s\", \"title\": \"제목\", \"contentHtml\": \"<p>본문</p>\", \"pinned\": false}"
						.formatted(type)));
	}

	private long postId(String token, String type) throws Exception {
		return ((Number) JsonPath.read(writePost(token, type).andReturn().getResponse().getContentAsString(), "$.id"))
				.longValue();
	}

	private ResultActions comment(String token, long postId) throws Exception {
		return mockMvc.perform(post("/api/posts/{id}/comments", postId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\": \"답신\"}"));
	}

	@ParameterizedTest
	@CsvSource({
			"POST, /api/reviews/1/comments", "POST, /api/posts/1/votes", "POST, /api/reviews/1/votes",
			"POST, /api/reports", "POST, /api/restaurants/1/reviews", "POST, /api/restaurants/1/menu-submissions",
			"POST, /api/store-reports", "PUT, /api/reviews/1", "PUT, /api/menu-submissions/1",
			"PUT, /api/users/me/profile-image", "PATCH, /api/users/me", "PATCH, /api/users/me/password",
			"DELETE, /api/users/me", "DELETE, /api/users/me/profile-image"})
	void adminCannotActAsMember(String method, String path) throws Exception {
		mockMvc.perform(request(HttpMethod.valueOf(method), path).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminWritesNoticesButNotGeneralLetters() throws Exception {
		writePost(adminToken, "NOTICE").andExpect(status().isCreated());
		writePost(adminToken, "GENERAL").andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_NOT_ALLOWED"));
	}

	@Test
	void adminRepliesOnlyUnderNotices() throws Exception {
		long notice = postId(adminToken, "NOTICE");
		long letter = postId(memberToken, "GENERAL");

		comment(adminToken, notice).andExpect(status().isCreated());
		comment(adminToken, letter).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_NOT_ALLOWED"));
		comment(memberToken, notice).andExpect(status().isCreated());
	}

	@Test
	void signingUpNeverMakesAnAdmin() throws Exception {
		long id = signUp("boss@calledshot.test", "사장");

		assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, id)).isEqualTo("USER");
	}

	@Test
	void membersCannotTakeTheConductorName() throws Exception {
		String token = verifiedTokenFor("new@calledshot.test", "SIGNUP");
		mockMvc.perform(post("/api/users")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"verificationToken\": \"%s\", \"password\": \"password1\", \"nickname\": \"조율자\", \"agreedToTerms\": true}"
								.formatted(token)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("RESERVED_NICKNAME"));

		mockMvc.perform(patch("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nickname\": \"조율자1\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("RESERVED_NICKNAME"));
	}

	@Test
	void passwordResetMailIsNotSentToAdmins() throws Exception {
		mails.clear();

		mockMvc.perform(post("/api/auth/email-verifications")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\": \"admin@calledshot.test\", \"purpose\": \"PASSWORD_RESET\"}"))
				.andExpect(status().is2xxSuccessful());

		assertThat(mails.sentTo("admin@calledshot.test")).isEmpty();
	}

	@Test
	void demotedAdminTokenLosesAdminAccess() throws Exception {
		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk());

		jdbc.update("UPDATE users SET role = 'USER' WHERE email = 'admin@calledshot.test'");
		clearPersistenceContext();
		userAccessCache.clear();

		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminCannotLinkSocialAccount() throws Exception {
		mockMvc.perform(post("/api/users/me/social-accounts/kakao/link")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_SOCIAL_NOT_ALLOWED"));
	}

	@Test
	void adminCannotLogInWithSocialAccount() throws Exception {
		socialLogin("kakao", "4242");
		jdbc.update("UPDATE users SET role = 'ADMIN' WHERE nickname <> '관리자' AND email IS NULL");
		clearPersistenceContext();

		MockHttpServletResponse response = socialLogin("kakao", "4242");

		assertThat(response.getRedirectedUrl()).isEqualTo("/login?error=admin");
	}

}
