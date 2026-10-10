package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

class SocialOnlyAccountTest extends IntegrationTest {

	private String token;

	@BeforeEach
	void loginWithKakao() throws Exception {
		token = accessTokenForSocial("kakao", "4242");
	}

	private ResultActions withdraw(String body) throws Exception {
		return mockMvc.perform(delete("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	@Test
	void withdrawWithConfirmationText() throws Exception {
		withdraw("{\"confirmation\": \"소멸합니다\"}").andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT status FROM users", String.class)).isEqualTo("WITHDRAWN");
	}

	@Test
	void wrongConfirmationIs400() throws Exception {
		withdraw("{\"confirmation\": \"탈퇴\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("WITHDRAW_CONFIRMATION_MISMATCH"));
		withdraw("{}").andExpect(status().isBadRequest());

		assertThat(jdbc.queryForObject("SELECT status FROM users", String.class)).isEqualTo("ACTIVE");
	}

	@Test
	void withdrawDeletesSocialAccounts() throws Exception {
		withdraw("{\"confirmation\": \"소멸합니다\"}");

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM social_account", Integer.class)).isZero();
		// 같은 소셜 계정으로 다시 들어오면 새 회원이 된다.
		socialLogin("kakao", "4242");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE status = 'ACTIVE'", Integer.class))
				.isEqualTo(1);
	}

	@Test
	void passwordUserStillNeedsPassword() throws Exception {
		// 비밀번호가 있는 계정은 확인 문구로 탈퇴할 수 없다.
		signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");

		withdraw("{\"confirmation\": \"소멸합니다\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
	}

	@Test
	void passwordUserWithdrawalAlsoDeletesLinkedSocialAccounts() throws Exception {
		signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
		jdbc.update("DELETE FROM social_account");
		long userId = jdbc.queryForObject("SELECT id FROM users WHERE email = 'me@calledshot.test'", Long.class);
		jdbc.update("INSERT INTO social_account (user_id, provider, provider_user_id, created_at) VALUES (?, 'NAVER', 'nv-1', NOW(6))",
				userId);

		withdraw("{\"password\": \"password1\"}").andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM social_account WHERE user_id = ?", Integer.class, userId))
				.isZero();
	}

}
