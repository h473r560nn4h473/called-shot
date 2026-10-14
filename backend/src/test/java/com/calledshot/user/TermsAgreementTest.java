package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

/** 약관 동의를 가입 때 받고 외부 계정으로 처음 온 회원은 동의하기 전까지 회원 활동을 막는다. */
class TermsAgreementTest extends IntegrationTest {

	private ResultActions me(String token) throws Exception {
		return mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	private ResultActions writePost(String token) throws Exception {
		return mockMvc.perform(post("/api/posts")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\": \"GENERAL\", \"title\": \"제목\", \"contentHtml\": \"<p>본문</p>\", \"pinned\": false}"));
	}

	@Test
	void signupWithoutAgreementIs400() throws Exception {
		String token = verifiedTokenFor("me@calledshot.test", "SIGNUP");

		mockMvc.perform(post("/api/users")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"verificationToken\": \"%s\", \"password\": \"password1\", \"nickname\": \"별지기\", \"agreedToTerms\": false}"
								.formatted(token)))
				.andExpect(status().isBadRequest());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isZero();
	}

	@Test
	void signupRecordsAgreement() throws Exception {
		long id = signUp("me@calledshot.test", "별지기");

		me(accessTokenFor("me@calledshot.test")).andExpect(jsonPath("$.termsAgreed").value(true));
		assertThat(jdbc.queryForObject("SELECT terms_version FROM users WHERE id = ?", String.class, id))
				.isEqualTo(TermsVersion.CURRENT);
	}

	@Test
	void firstSocialLoginIsPendingUntilAgreed() throws Exception {
		String token = accessTokenForNewSocial("kakao", "4242");
		long restaurant = insertRestaurant("s-1", "별 국밥", "한식", 37.5, 127.0);

		me(token).andExpect(jsonPath("$.termsAgreed").value(false));
		writePost(token).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("TERMS_NOT_AGREED"));
		writeReview(token, restaurant, reviewJson(5, "맛있어요", today(), "[]"))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("TERMS_NOT_AGREED"));
		mockMvc.perform(post("/api/reviews/1/votes").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"UP\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/posts/1/comments").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON).content("{\"content\": \"답신\"}"))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/users/me/terms-agreement").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNoContent());
		clearPersistenceContext();

		me(token).andExpect(jsonPath("$.termsAgreed").value(true));
		writePost(token).andExpect(status().isCreated());
	}

	@Test
	void pendingMemberCanWithdraw() throws Exception {
		String token = accessTokenForNewSocial("kakao", "4242");

		mockMvc.perform(delete("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"confirmation\": \"소멸합니다\"}"))
				.andExpect(status().isNoContent());
	}

	@Test
	void adminCountsAsAgreed() throws Exception {
		long id = signUpAdmin("admin@calledshot.test", "관리자");
		jdbc.update("UPDATE users SET terms_version = NULL WHERE id = ?", id);
		clearPersistenceContext();
		userAccessCache.clear();
		String token = accessTokenFor("admin@calledshot.test");

		me(token).andExpect(jsonPath("$.termsAgreed").value(true));
		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk());
	}

	@Test
	void outdatedVersionIsPending() throws Exception {
		long id = signUp("me@calledshot.test", "별지기");
		jdbc.update("UPDATE users SET terms_version = '2000-01' WHERE id = ?", id);
		clearPersistenceContext();
		userAccessCache.clear();

		me(accessTokenFor("me@calledshot.test")).andExpect(jsonPath("$.termsAgreed").value(false));
	}

}
