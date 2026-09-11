package com.calledshot.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;

class PasswordResetTest extends IntegrationTest {

	@BeforeEach
	void registerUser() throws Exception {
		signUp("me@calledshot.test", "별지기");
	}

	private ResultActions reset(String token, String newPassword) throws Exception {
		return mockMvc.perform(post("/api/auth/password-reset")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"verificationToken\": \"%s\", \"newPassword\": \"%s\"}".formatted(token, newPassword)));
	}

	@Test
	void resetChangesPasswordAndSignsOutEverywhere() throws Exception {
		String refreshToken = login("me@calledshot.test", "password1").andReturn().getResponse()
				.getCookie("refresh_token").getValue();

		reset(verifiedTokenFor("me@calledshot.test", "PASSWORD_RESET"), "newpass123")
				.andExpect(status().isNoContent());

		login("me@calledshot.test", "newpass123").andExpect(status().isOk());
		login("me@calledshot.test", "password1").andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/auth/reissue").cookie(new Cookie("refresh_token", refreshToken)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void signupTokenCannotResetPassword() throws Exception {
		// 가입용 인증은 이미 가입된 주소에는 코드를 보내지 않으므로 아직 가입하지 않은 주소로 받은 토큰을 쓴다.
		String signupToken = verifiedTokenFor("new@calledshot.test", "SIGNUP");

		reset(signupToken, "newpass123")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));
	}

	@Test
	void weakNewPasswordIs400() throws Exception {
		reset(verifiedTokenFor("me@calledshot.test", "PASSWORD_RESET"), "abcdefgh")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("newPassword"));
	}

	@Test
	void withdrawnUserCannotReset() throws Exception {
		String resetToken = verifiedTokenFor("me@calledshot.test", "PASSWORD_RESET");
		mockMvc.perform(delete("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenFor("me@calledshot.test"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"password\": \"password1\"}"))
				.andExpect(status().isNoContent());

		reset(resetToken, "newpass123")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));
	}

}
