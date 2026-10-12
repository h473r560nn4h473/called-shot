package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

import com.calledshot.support.IntegrationTest;

class OAuth2AuthorizationTest extends IntegrationTest {

	@ParameterizedTest
	@CsvSource({
			"google, https://accounts.google.com/o/oauth2/v2/auth",
			"naver,  https://nid.naver.com/oauth2.0/authorize",
			"kakao,  https://kauth.kakao.com/oauth/authorize"})
	void redirectsToProviderWithStateCookie(String provider, String authorizationUri) throws Exception {
		MockHttpServletResponse response = mockMvc.perform(get("/api/oauth2/authorization/" + provider))
				.andReturn().getResponse();

		assertThat(response.getStatus()).isEqualTo(302);
		String location = response.getHeader(HttpHeaders.LOCATION);
		assertThat(location).startsWith(authorizationUri)
				.contains("client_id=test-" + provider)
				.contains("state=")
				// 프록시(Nginx) 뒤에서도 콘솔에 등록한 https 주소와 같도록 요청 주소가 아니라 설정한 서비스 주소로 만든다.
				.contains("redirect_uri=https://calledshot.test/api/login/oauth2/code/" + provider);
		assertThat(response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME)).isNotNull();
	}

	@Test
	void googleAsksOnlyForProfile() throws Exception {
		String location = mockMvc.perform(get("/api/oauth2/authorization/google"))
				.andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

		assertThat(location).contains("scope=profile&").doesNotContain("email");
	}

	@Test
	void onlyGoogleAsksForOfflineAccessToGetARefreshToken() throws Exception {
		String google = mockMvc.perform(get("/api/oauth2/authorization/google"))
				.andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
		String naver = mockMvc.perform(get("/api/oauth2/authorization/naver"))
				.andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

		assertThat(google).contains("access_type=offline");
		assertThat(naver).doesNotContain("access_type");
	}

	@Test
	void unknownProviderIsNotRedirected() throws Exception {
		MockHttpServletResponse response = mockMvc.perform(get("/api/oauth2/authorization/facebook"))
				.andReturn().getResponse();

		assertThat(response.getStatus()).isNotEqualTo(302);
		assertThat(response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME)).isNull();
	}

	@Test
	void defaultLoginPageIsDisabled() throws Exception {
		// 스프링 시큐리티가 만드는 기본 로그인 화면이 프론트의 /login 을 가리지 않아야 한다.
		MockHttpServletResponse response = mockMvc.perform(get("/login")).andReturn().getResponse();

		assertThat(response.getStatus()).isEqualTo(404);
		assertThat(response.getContentAsString()).doesNotContain("Login with OAuth 2.0");
	}

}
