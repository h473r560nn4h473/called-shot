package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.test.web.servlet.MvcResult;

import com.calledshot.support.FakeOAuth2Config;
import com.calledshot.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

class SocialLoginFlowTest extends IntegrationTest {

	private static final String REFRESH_COOKIE = "refresh_token";

	@Autowired
	OAuth2AuthorizedClientService authorizedClientService;

	private MockHttpServletResponse reissue(Cookie refresh) throws Exception {
		return mockMvc.perform(post("/api/auth/reissue").cookie(refresh)).andReturn().getResponse();
	}

	@Test
	void loginSetsRefreshCookieAndRedirectsWithoutToken() throws Exception {
		MockHttpServletResponse response = socialLogin("kakao", "4242");

		assertThat(response.getStatus()).isEqualTo(302);
		// 토큰은 URL에 싣지 않는다. 프론트 콜백 화면이 쿠키로 재발급을 요청해 Access 토큰을 받는다.
		assertThat(response.getRedirectedUrl()).isEqualTo("/oauth/callback");
		assertThat(response.getCookie(REFRESH_COOKIE)).isNotNull();
		assertThat(response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME).getMaxAge()).isZero();
	}

	@Test
	void providerTokensAreNotKeptOnServer() throws Exception {
		// 로그인 뒤에는 제공자의 Access 토큰이 필요 없다. 기본 설정은 로그인마다 메모리(또는 세션)에 쌓아 둔다.
		socialLogin("kakao", "4242");

		assertThat((Object) authorizedClientService.loadAuthorizedClient("kakao", "4242")).isNull();
	}

	@Test
	void loginDoesNotCreateServerSession() throws Exception {
		MockHttpServletResponse authorization = mockMvc.perform(get("/api/oauth2/authorization/kakao"))
				.andReturn().getResponse();

		MvcResult callback = mockMvc.perform(get("/api/login/oauth2/code/kakao")
						.param("code", "4242")
						.param("state", stateOf(authorization))
						.cookie(authorization.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME)))
				.andReturn();

		assertThat(callback.getRequest().getSession(false)).isNull();
	}

	@Test
	void logoutAlsoDropsUnfinishedSocialLogin() throws Exception {
		// 공용 PC에서 연동을 시작만 하고 로그아웃한 뒤 다른 사람이 뒤로 가기로 제공자 화면을 이어 가지 못하게 한다.
		MockHttpServletResponse response = mockMvc.perform(post("/api/auth/logout")).andReturn().getResponse();

		assertThat(response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME).getMaxAge()).isZero();
	}

	@Test
	void reissueAfterSocialLoginGivesAccessToSocialAccount() throws Exception {
		Cookie refresh = socialLogin("naver", "nv-1").getCookie(REFRESH_COOKIE);

		String accessToken = JsonPath.read(reissue(refresh).getContentAsString(), "$.accessToken");
		String me = mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andReturn().getResponse().getContentAsString();

		assertThat((String) JsonPath.read(me, "$.nickname")).matches("^별\\d{6}$");
		assertThat((Object) JsonPath.read(me, "$.email")).isNull();
	}

	@Test
	void sameSocialAccountLogsIntoSameUser() throws Exception {
		socialLogin("kakao", "4242");
		socialLogin("kakao", "4242");

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
	}

	@Test
	void suspendedUserIsRedirectedWithoutTokens() throws Exception {
		socialLogin("kakao", "4242");
		jdbc.update("UPDATE users SET status = 'SUSPENDED'");
		clearPersistenceContext();

		MockHttpServletResponse response = socialLogin("kakao", "4242");

		assertThat(response.getRedirectedUrl()).isEqualTo("/login?error=suspended");
		assertThat(response.getCookie(REFRESH_COOKIE)).isNull();
	}

	@Test
	void providerFailureRedirectsToLogin() throws Exception {
		MockHttpServletResponse response = socialLogin("kakao", FakeOAuth2Config.FAILING_CODE);

		assertThat(response.getRedirectedUrl()).isEqualTo("/login?error=social");
		assertThat(response.getCookie(REFRESH_COOKIE)).isNull();
	}

	@Test
	void callbackWithoutStateCookieFails() throws Exception {
		MockHttpServletResponse authorization = mockMvc.perform(get("/api/oauth2/authorization/kakao"))
				.andReturn().getResponse();

		MockHttpServletResponse response = mockMvc.perform(get("/api/login/oauth2/code/kakao")
						.param("code", "4242").param("state", stateOf(authorization)))
				.andReturn().getResponse();

		assertThat(response.getRedirectedUrl()).isEqualTo("/login?error=social");
		assertThat(response.getCookie(REFRESH_COOKIE)).isNull();
	}

	@Test
	void callbackStartedInAnotherBrowserFails() throws Exception {
		// 공격자가 자기 계정으로 시작한 로그인의 콜백(state)을 피해자가 열어도 피해자 브라우저의 쿠키와 맞지 않는다.
		MockHttpServletResponse attackers = mockMvc.perform(get("/api/oauth2/authorization/kakao")).andReturn().getResponse();
		MockHttpServletResponse victims = mockMvc.perform(get("/api/oauth2/authorization/kakao")).andReturn().getResponse();

		MockHttpServletResponse response = mockMvc.perform(get("/api/login/oauth2/code/kakao")
						.param("code", "4242")
						.param("state", stateOf(attackers))
						.cookie(victims.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME)))
				.andReturn().getResponse();

		assertThat(response.getRedirectedUrl()).isEqualTo("/login?error=social");
		assertThat(response.getCookie(REFRESH_COOKIE)).isNull();
	}

}
