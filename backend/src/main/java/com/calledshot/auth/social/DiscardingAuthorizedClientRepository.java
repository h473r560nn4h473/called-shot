package com.calledshot.auth.social;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/**
 * 제공자에게서 받은 Access 토큰을 보관하지 않는다. 로그인 뒤에 제공자 API를 부를 일이 없기 때문이다.
 * 기본 설정은 로그인할 때마다 서버 메모리(로그인 전이면 세션)에 쌓아 두므로 쓰지도 않는 남의 토큰이 계속 늘어난다.
 * Refresh 토큰만 같은 요청 안에서 로그인 성공 처리로 넘긴다. 탈퇴·연동 해제 때 제공자 쪽 연결을 끊는 데 쓴다.
 */
public class DiscardingAuthorizedClientRepository implements OAuth2AuthorizedClientRepository {

	private static final String REFRESH_TOKEN = DiscardingAuthorizedClientRepository.class.getName() + ".refreshToken";

	/** 이번 로그인에서 제공자가 준 Refresh 토큰. 주지 않았으면 null. */
	public static String refreshTokenOf(HttpServletRequest request) {
		return (String) request.getAttribute(REFRESH_TOKEN);
	}

	@Override
	public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String clientRegistrationId,
			Authentication principal, HttpServletRequest request) {
		return null;
	}

	@Override
	public void saveAuthorizedClient(OAuth2AuthorizedClient authorizedClient, Authentication principal,
			HttpServletRequest request, HttpServletResponse response) {
		if (authorizedClient.getRefreshToken() != null) {
			request.setAttribute(REFRESH_TOKEN, authorizedClient.getRefreshToken().getTokenValue());
		}
	}

	@Override
	public void removeAuthorizedClient(String clientRegistrationId, Authentication principal,
			HttpServletRequest request, HttpServletResponse response) {
	}

}
