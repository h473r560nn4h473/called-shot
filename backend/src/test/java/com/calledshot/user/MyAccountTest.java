package com.calledshot.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

class MyAccountTest extends IntegrationTest {

	private long userId;
	private String token;

	@BeforeEach
	void loginUser() throws Exception {
		userId = signUp("me@calledshot.test", "별지기");
		token = accessTokenFor("me@calledshot.test");
	}

	private ResultActions changeNickname(String nickname) throws Exception {
		return mockMvc.perform(patch("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nickname\": \"%s\"}".formatted(nickname)));
	}

	private ResultActions changePassword(String current, String next) throws Exception {
		return mockMvc.perform(patch("/api/users/me/password")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\": \"%s\", \"newPassword\": \"%s\"}".formatted(current, next)));
	}

	private ResultActions withdraw(String password) throws Exception {
		return mockMvc.perform(delete("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"password\": \"%s\"}".formatted(password)));
	}

	@Test
	void changeNickname() throws Exception {
		changeNickname("새닉네임")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nickname").value("새닉네임"));
	}

	@Test
	void keepingSameNicknameIsOk() throws Exception {
		changeNickname("별지기").andExpect(status().isOk());
	}

	@Test
	void takenNicknameIs409() throws Exception {
		signUp("you@calledshot.test", "다른사람");

		changeNickname("다른사람")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
	}

	@Test
	void invalidNicknameIs400() throws Exception {
		changeNickname("탈퇴회원#1")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("nickname"));
	}

	@Test
	void changePassword() throws Exception {
		changePassword("password1", "newpass99").andExpect(status().isNoContent());

		login("me@calledshot.test", "newpass99").andExpect(status().isOk());
		login("me@calledshot.test", "password1").andExpect(status().isUnauthorized());
	}

	@Test
	void wrongCurrentPasswordIs400() throws Exception {
		changePassword("wrong1234", "newpass99")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"))
				.andExpect(jsonPath("$.message").value("비밀번호가 올바르지 않습니다."));
	}

	@Test
	void withdrawAnonymizesAndBlocksLogin() throws Exception {
		withdraw("password1").andExpect(status().isNoContent());
		clearPersistenceContext();

		Map<String, Object> row = jdbc.queryForMap(
				"SELECT email, password_hash, nickname, status, deleted_at FROM users WHERE id = ?", userId);
		assertThat(row.get("email")).isNull();
		assertThat(row.get("password_hash")).isNull();
		assertThat(row.get("nickname")).isEqualTo("탈퇴회원#" + userId);
		assertThat(row.get("status")).isEqualTo("WITHDRAWN");
		assertThat(row.get("deleted_at")).isNotNull();
		login("me@calledshot.test", "password1").andExpect(status().isUnauthorized());
	}

	@Test
	void oldAccessTokenAfterWithdrawIs401() throws Exception {
		withdraw("password1").andExpect(status().isNoContent());

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void refreshTokensAreRevokedOnWithdraw() throws Exception {
		String refreshToken = login("me@calledshot.test", "password1").andReturn().getResponse()
				.getCookie("refresh_token").getValue();

		withdraw("password1").andExpect(status().isNoContent());

		mockMvc.perform(post("/api/auth/reissue").cookie(new Cookie("refresh_token", refreshToken)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void sameEmailCanSignUpAgain() throws Exception {
		withdraw("password1").andExpect(status().isNoContent());

		String token = verifiedTokenFor("me@calledshot.test", "SIGNUP");
		mockMvc.perform(post("/api/users")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"verificationToken\": \"%s\", \"password\": \"password1\", \"nickname\": \"별지기\", \"agreedToTerms\": true}"
								.formatted(token)))
				.andExpect(status().isCreated());
	}

	@Test
	void withdrawWithWrongPasswordIs400() throws Exception {
		withdraw("wrong1234")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
	}

	@Test
	void nonAsciiNewPasswordIs400() throws Exception {
		changePassword("password1", "a1" + "가".repeat(30))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("newPassword"));
	}

	@Test
	void changePasswordSignsOutEveryDevice() throws Exception {
		String refreshToken = login("me@calledshot.test", "password1").andReturn().getResponse()
				.getCookie("refresh_token").getValue();

		changePassword("password1", "newpass99")
				.andExpect(status().isNoContent())
				.andExpect(cookie().maxAge("refresh_token", 0));

		mockMvc.perform(post("/api/auth/reissue").cookie(new Cookie("refresh_token", refreshToken)))
				.andExpect(status().isUnauthorized());
	}

}
