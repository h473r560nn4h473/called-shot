package com.calledshot.support;

import java.util.List;
import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * 테스트용 가짜 소셜 로그인 제공자. 실제 구글·네이버·카카오 서버를 부르지 않는다.
 * 콜백의 code 값을 그대로 그 제공자의 회원 ID로 쓴다(code=fail 이면 사용자 정보 조회 실패).
 * code 가 rt- 로 시작하면 Refresh 토큰(refresh-코드)도 준다. 그 밖에는 주지 않아 제공자 연결 끊기도 부르지 않는다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FakeOAuth2Config {

	public static final String FAILING_CODE = "fail";
	public static final String REFRESH_CODE_PREFIX = "rt-";

	@Bean
	OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> fakeAccessTokenResponseClient() {
		return grantRequest -> {
			String code = grantRequest.getAuthorizationExchange().getAuthorizationResponse().getCode();
			OAuth2AccessTokenResponse.Builder response = OAuth2AccessTokenResponse.withToken(code)
					.tokenType(OAuth2AccessToken.TokenType.BEARER)
					.expiresIn(3600);
			if (code.startsWith(REFRESH_CODE_PREFIX)) {
				response.refreshToken("refresh-" + code);
			}
			return response.build();
		};
	}

	@Bean
	OAuth2UserService<OAuth2UserRequest, OAuth2User> fakeOAuth2UserService() {
		return userRequest -> {
			String id = userRequest.getAccessToken().getTokenValue();
			if (FAILING_CODE.equals(id)) {
				throw new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info_response"));
			}
			// 제공자마다 다른 실제 응답 모양을 흉내 낸다.
			return switch (userRequest.getClientRegistration().getRegistrationId()) {
				case "google" -> user(Map.of("sub", id), "sub");
				case "naver" -> user(Map.of("resultcode", "00", "response", Map.of("id", id)), "response");
				default -> user(Map.of("id", Long.parseLong(id)), "id");
			};
		};
	}

	private static OAuth2User user(Map<String, Object> attributes, String nameAttribute) {
		return new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("OAUTH2_USER")), attributes, nameAttribute);
	}

}
