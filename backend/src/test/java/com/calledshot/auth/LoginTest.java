package com.calledshot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

import com.calledshot.support.IntegrationTest;

class LoginTest extends IntegrationTest {

	@Test
	void loginReturnsAccessTokenThatOpensMe() throws Exception {
		long id = signUp("me@calledshot.test", "별지기");

		login("me@calledshot.test", "password1")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isString())
				.andExpect(jsonPath("$.expiresIn").value(1800));

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenFor("me@calledshot.test")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.email").value("me@calledshot.test"))
				.andExpect(jsonPath("$.nickname").value("별지기"))
				.andExpect(jsonPath("$.role").value("USER"));
	}

	@Test
	void wrongPasswordIs401() throws Exception {
		signUp("me@calledshot.test", "별지기");

		login("me@calledshot.test", "wrong1234")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
				.andExpect(jsonPath("$.message").value("이메일 또는 비밀번호가 올바르지 않습니다."));
	}

	@Test
	void unknownEmailLooksSameAsWrongPassword() throws Exception {
		signUp("me@calledshot.test", "별지기");

		MvcResult wrongPassword = login("me@calledshot.test", "wrong1234").andReturn();
		MvcResult unknownEmail = login("nobody@calledshot.test", "password1").andReturn();

		assertThat(unknownEmail.getResponse().getStatus()).isEqualTo(wrongPassword.getResponse().getStatus());
		assertThat(unknownEmail.getResponse().getContentAsString())
				.isEqualTo(wrongPassword.getResponse().getContentAsString());
	}

	@Test
	void suspendedAccountIs403() throws Exception {
		long id = signUp("me@calledshot.test", "별지기");
		jdbc.update("UPDATE users SET status = 'SUSPENDED', suspended_until = DATE_ADD(NOW(6), INTERVAL 1 DAY) WHERE id = ?", id);
		clearPersistenceContext();

		login("me@calledshot.test", "password1")
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
	}

	@Test
	void expiredSuspensionIsLifted() throws Exception {
		long id = signUp("me@calledshot.test", "별지기");
		jdbc.update("UPDATE users SET status = 'SUSPENDED', suspended_until = DATE_SUB(NOW(6), INTERVAL 1 DAY) WHERE id = ?", id);
		clearPersistenceContext();

		login("me@calledshot.test", "password1").andExpect(status().isOk());
		clearPersistenceContext();

		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id)).isEqualTo("ACTIVE");
	}

	@Test
	void tamperedTokenIs401() throws Exception {
		signUp("me@calledshot.test", "별지기");
		String token = accessTokenFor("me@calledshot.test");
		String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void expiredTokenIs401() throws Exception {
		signUp("me@calledshot.test", "별지기");
		String token = accessTokenFor("me@calledshot.test");

		clock.advance(Duration.ofMinutes(31));

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void brokenTokenStillAllowsPublicPick() throws Exception {
		mockMvc.perform(get("/api/picks")
						.param("lat", "37.5178").param("lng", "126.8863").param("radius", "300")
						.header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NO_RESTAURANT_IN_RADIUS"));
	}

	@Test
	void pickByLoggedInUserIsLogged() throws Exception {
		long id = signUp("me@calledshot.test", "별지기");
		insertRestaurant("8101", "국밥집", "음식 › 한식 › 백반/한정식", 37.5180, 126.8863);

		mockMvc.perform(get("/api/picks")
						.param("lat", "37.5178").param("lng", "126.8863").param("radius", "300")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenFor("me@calledshot.test")))
				.andExpect(status().isOk());

		assertThat(jdbc.queryForObject("SELECT user_id FROM pick_log", Long.class)).isEqualTo(id);
	}

}
