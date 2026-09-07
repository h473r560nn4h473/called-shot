package com.calledshot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class RefreshTokenTest extends IntegrationTest {

	private static final String COOKIE = "refresh_token";

	@BeforeEach
	void createUser() throws Exception {
		signUp("me@calledshot.test", "별지기");
	}

	private String loginAndGetRefreshToken() throws Exception {
		return login("me@calledshot.test", "password1").andReturn().getResponse().getCookie(COOKIE).getValue();
	}

	private MvcResult reissue(String refreshToken) throws Exception {
		return mockMvc.perform(post("/api/auth/reissue").cookie(new Cookie(COOKIE, refreshToken))).andReturn();
	}

	@Test
	void loginSetsSecureRefreshCookie() throws Exception {
		login("me@calledshot.test", "password1")
				.andExpect(status().isOk())
				.andExpect(cookie().exists(COOKIE))
				.andExpect(cookie().httpOnly(COOKIE, true))
				.andExpect(cookie().secure(COOKIE, true))
				.andExpect(cookie().path(COOKIE, "/api/auth"))
				.andExpect(cookie().maxAge(COOKIE, 1_209_600))
				.andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")));
	}

	@Test
	void reissueReturnsNewAccessTokenAndRotatesCookie() throws Exception {
		String first = loginAndGetRefreshToken();

		MvcResult result = reissue(first);

		assertThat(result.getResponse().getStatus()).isEqualTo(200);
		String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
		String second = result.getResponse().getCookie(COOKIE).getValue();
		assertThat(second).isNotEqualTo(first);
		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk());
	}

	@Test
	void reusedRefreshTokenIs401() throws Exception {
		String first = loginAndGetRefreshToken();
		reissue(first);

		mockMvc.perform(post("/api/auth/reissue").cookie(new Cookie(COOKIE, first)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"))
				.andExpect(jsonPath("$.message").value("다시 로그인해 주세요."));
	}

	@Test
	void reissueWithoutCookieIs401() throws Exception {
		mockMvc.perform(post("/api/auth/reissue"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void logoutRevokesCurrentDeviceOnly() throws Exception {
		String phone = loginAndGetRefreshToken();
		String laptop = loginAndGetRefreshToken();

		mockMvc.perform(post("/api/auth/logout").cookie(new Cookie(COOKIE, phone)))
				.andExpect(status().isNoContent())
				.andExpect(cookie().maxAge(COOKIE, 0));

		assertThat(reissue(phone).getResponse().getStatus()).isEqualTo(401);
		assertThat(reissue(laptop).getResponse().getStatus()).isEqualTo(200);
	}

	@Test
	void logoutWithoutCookieIs204() throws Exception {
		mockMvc.perform(post("/api/auth/logout"))
				.andExpect(status().isNoContent());
	}

}
