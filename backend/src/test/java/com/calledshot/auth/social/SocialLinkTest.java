package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class SocialLinkTest extends IntegrationTest {

	private ResultActions startLink(String accessToken, String provider) throws Exception {
		return mockMvc.perform(post("/api/users/me/social-accounts/{provider}/link", provider)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	/** 연동하기 → 제공자 화면(가짜) → 콜백까지 진행한 응답 */
	private MockHttpServletResponse link(String accessToken, String provider, String providerUserId) throws Exception {
		MockHttpServletResponse started = startLink(accessToken, provider).andExpect(status().isOk())
				.andReturn().getResponse();
		String authorizationUrl = JsonPath.read(started.getContentAsString(), "$.authorizationUrl");
		return mockMvc.perform(get("/api/login/oauth2/code/" + provider)
						.param("code", providerUserId)
						.param("state", stateIn(authorizationUrl))
						.cookie(started.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME)))
				.andReturn().getResponse();
	}

	private String me(String accessToken) throws Exception {
		return mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andReturn().getResponse().getContentAsString();
	}

	private ResultActions unlink(String accessToken, String provider) throws Exception {
		return mockMvc.perform(delete("/api/users/me/social-accounts/{provider}", provider)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
	}

	@Test
	void startLinkReturnsProviderUrlAndStateCookie() throws Exception {
		signUp("me@calledshot.test", "별지기");

		MockHttpServletResponse response = startLink(accessTokenFor("me@calledshot.test"), "kakao")
				.andExpect(status().isOk())
				.andReturn().getResponse();

		assertThat((String) JsonPath.read(response.getContentAsString(), "$.authorizationUrl"))
				.startsWith("https://kauth.kakao.com/oauth/authorize");
		assertThat(response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME)).isNotNull();
	}

	@Test
	void linkAddsProviderToCurrentUser() throws Exception {
		signUp("me@calledshot.test", "별지기");
		String token = accessTokenFor("me@calledshot.test");

		MockHttpServletResponse response = link(token, "kakao", "4242");

		assertThat(response.getRedirectedUrl()).isEqualTo("/me?linked=kakao");
		// 이미 로그인한 상태이므로 새 로그인 토큰은 주지 않는다.
		assertThat(response.getCookie("refresh_token")).isNull();
		List<String> providers = JsonPath.read(me(token), "$.socialProviders");
		assertThat(providers).containsExactly("kakao");
	}

	@Test
	void linkedAccountLogsIntoSameUser() throws Exception {
		signUp("me@calledshot.test", "별지기");
		link(accessTokenFor("me@calledshot.test"), "naver", "nv-1");

		String socialToken = accessTokenForSocial("naver", "nv-1");

		assertThat((String) JsonPath.read(me(socialToken), "$.email")).isEqualTo("me@calledshot.test");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
	}

	@Test
	void linkUsedByAnotherUserIsRejected() throws Exception {
		socialLogin("kakao", "4242");
		long otherUserId = jdbc.queryForObject("SELECT user_id FROM social_account", Long.class);
		signUp("me@calledshot.test", "별지기");

		MockHttpServletResponse response = link(accessTokenFor("me@calledshot.test"), "kakao", "4242");

		assertThat(response.getRedirectedUrl()).isEqualTo("/me?linkError=in-use");
		assertThat(jdbc.queryForObject("SELECT user_id FROM social_account", Long.class)).isEqualTo(otherUserId);
	}

	@Test
	void secondAccountForSameProviderIsRejected() throws Exception {
		signUp("me@calledshot.test", "별지기");
		String token = accessTokenFor("me@calledshot.test");
		link(token, "kakao", "1");

		startLink(token, "kakao")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SOCIAL_PROVIDER_ALREADY_LINKED"));
	}

	@Test
	void unknownProviderIs400() throws Exception {
		signUp("me@calledshot.test", "별지기");

		startLink(accessTokenFor("me@calledshot.test"), "facebook").andExpect(status().isBadRequest());
	}

	@Test
	void linkRequiresLogin() throws Exception {
		mockMvc.perform(post("/api/users/me/social-accounts/kakao/link")).andExpect(status().isUnauthorized());
	}

	@Test
	void unlinkRemovesProvider() throws Exception {
		signUp("me@calledshot.test", "별지기");
		String token = accessTokenFor("me@calledshot.test");
		link(token, "kakao", "4242");

		unlink(token, "kakao").andExpect(status().isNoContent());

		List<String> providers = JsonPath.read(me(token), "$.socialProviders");
		assertThat(providers).isEmpty();
	}

	@Test
	void cannotUnlinkLastLoginMethod() throws Exception {
		String token = accessTokenForSocial("kakao", "4242");

		unlink(token, "kakao")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LAST_LOGIN_METHOD"));
	}

	@Test
	void socialOnlyUserCanUnlinkOneOfTwo() throws Exception {
		String token = accessTokenForSocial("kakao", "4242");
		link(token, "google", "g-1");

		unlink(token, "kakao").andExpect(status().isNoContent());

		List<String> providers = JsonPath.read(me(token), "$.socialProviders");
		assertThat(providers).containsExactly("google");
	}

	@Test
	void unlinkingNotLinkedProviderIs404() throws Exception {
		signUp("me@calledshot.test", "별지기");

		unlink(accessTokenFor("me@calledshot.test"), "google").andExpect(status().isNotFound());
	}

	@Test
	void meShowsWhetherPasswordExists() throws Exception {
		signUp("me@calledshot.test", "별지기");

		assertThat((Boolean) JsonPath.read(me(accessTokenFor("me@calledshot.test")), "$.hasPassword")).isTrue();
		assertThat((Boolean) JsonPath.read(me(accessTokenForSocial("kakao", "4242")), "$.hasPassword")).isFalse();
	}

}
