package com.calledshot.auth.social;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import com.calledshot.global.security.JwtProperties;
import com.calledshot.support.MutableClock;

class SignedCookieAuthorizationRequestRepositoryTest {

	private static final String SECRET = "Y2FsbGVkLXNob3QtdGVzdC1zZWNyZXQta2V5LTMyLWJ5dGVzISE=";

	private final MutableClock clock = new MutableClock(Instant.parse("2026-09-22T10:00:00Z"), ZoneId.of("Asia/Seoul"));
	private final SignedCookieAuthorizationRequestRepository repository = new SignedCookieAuthorizationRequestRepository(
			new JwtProperties(SECRET, Duration.ofMinutes(30), Duration.ofDays(14)), clock);

	private static OAuth2AuthorizationRequest authorizationRequest(String state) {
		return OAuth2AuthorizationRequest.authorizationCode()
				.authorizationUri("https://kauth.kakao.com/oauth/authorize")
				.clientId("test-kakao")
				.redirectUri("http://localhost/api/login/oauth2/code/kakao")
				.state(state)
				.attributes(attributes -> attributes.put("registration_id", "kakao"))
				.build();
	}

	/** 저장할 때 내려간 쿠키 값 */
	private String savedCookie(OAuth2AuthorizationRequest authorizationRequest) {
		MockHttpServletResponse response = new MockHttpServletResponse();
		repository.saveAuthorizationRequest(authorizationRequest, new MockHttpServletRequest(), response);
		return response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME).getValue();
	}

	private static MockHttpServletRequest callback(String cookieValue, String state) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setCookies(new Cookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME, cookieValue));
		request.setParameter("state", state);
		return request;
	}

	@Test
	void savedRequestComesBackOnCallback() {
		String cookie = savedCookie(authorizationRequest("state-1"));

		OAuth2AuthorizationRequest loaded = repository.loadAuthorizationRequest(callback(cookie, "state-1"));

		assertThat(loaded).isNotNull();
		assertThat(loaded.getState()).isEqualTo("state-1");
		assertThat(loaded.getClientId()).isEqualTo("test-kakao");
		assertThat((String) loaded.getAttribute("registration_id")).isEqualTo("kakao");
	}

	@Test
	void cookieIsHttpOnlySecureLaxAndShortLived() {
		MockHttpServletResponse response = new MockHttpServletResponse();
		repository.saveAuthorizationRequest(authorizationRequest("s"), new MockHttpServletRequest(), response);

		String header = response.getHeader(HttpHeaders.SET_COOKIE);
		assertThat(header).contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/api", "Max-Age=180");
	}

	@Test
	void differentStateIsRejected() {
		// 다른 사람이 시작한 로그인의 콜백 URL을 열어도 내 브라우저 쿠키의 state와 맞지 않으면 진행되지 않는다.
		String cookie = savedCookie(authorizationRequest("mine"));

		assertThat(repository.loadAuthorizationRequest(callback(cookie, "attackers"))).isNull();
	}

	@Test
	void tamperedCookieIsIgnored() {
		String cookie = savedCookie(authorizationRequest("state-1"));
		char last = cookie.charAt(cookie.indexOf('.') - 1);
		String tampered = cookie.substring(0, cookie.indexOf('.') - 1) + (last == 'A' ? 'B' : 'A')
				+ cookie.substring(cookie.indexOf('.'));

		assertThat(repository.loadAuthorizationRequest(callback(tampered, "state-1"))).isNull();
		assertThat(repository.loadAuthorizationRequest(callback("garbage", "state-1"))).isNull();
	}

	@Test
	void expiresAfterThreeMinutes() {
		String cookie = savedCookie(authorizationRequest("state-1"));
		clock.advance(Duration.ofMinutes(4));

		assertThat(repository.loadAuthorizationRequest(callback(cookie, "state-1"))).isNull();
	}

	@Test
	void removeExpiresCookieAndExposesLinkUser() {
		OAuth2AuthorizationRequest linking = OAuth2AuthorizationRequest.from(authorizationRequest("state-1"))
				.attributes(attributes -> attributes.put(SignedCookieAuthorizationRequestRepository.LINK_USER_ID, 7L))
				.build();
		MockHttpServletRequest request = callback(savedCookie(linking), "state-1");
		MockHttpServletResponse response = new MockHttpServletResponse();

		OAuth2AuthorizationRequest removed = repository.removeAuthorizationRequest(request, response);

		assertThat(removed).isNotNull();
		assertThat(response.getCookie(SignedCookieAuthorizationRequestRepository.COOKIE_NAME).getMaxAge()).isZero();
		assertThat(SignedCookieAuthorizationRequestRepository.linkUserIdOf(request)).isEqualTo(7L);
	}

}
