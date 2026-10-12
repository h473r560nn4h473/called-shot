package com.calledshot.auth.social;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.calledshot.auth.AuthService;
import com.calledshot.auth.RefreshTokenCookie;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;

/**
 * 제공자 인증이 끝난 뒤의 처리. 토큰을 URL에 싣지 않고 Refresh 쿠키만 심은 뒤 프론트 콜백 화면으로 보낸다.
 * 프론트는 그 화면에서 재발급(/api/auth/reissue)을 불러 Access 토큰을 받는다.
 * 브라우저 이동 중이라 JSON 오류를 줄 수 없으므로 실패는 로그인 화면 주소의 error 값으로 알린다.
 * 마이페이지에서 시작한 연동이면(인가 요청 쿠키에 연동할 회원 id가 있으면) 로그인 대신 그 회원에 연결한다.
 */
@Component
@RequiredArgsConstructor
public class SocialLoginSuccessHandler implements AuthenticationSuccessHandler {

	static final String CALLBACK_PATH = "/oauth/callback";
	static final String MY_PAGE_PATH = "/me";

	private final AuthService authService;
	private final SocialAccountService socialAccountService;
	private final RefreshTokenCookie refreshTokenCookie;

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException {
		OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
		SocialProfile profile = SocialProfile.from(token.getAuthorizedClientRegistrationId(),
				token.getPrincipal().getAttributes());
		Long linkUserId = SignedCookieAuthorizationRequestRepository.linkUserIdOf(request);
		if (linkUserId != null) {
			link(response, linkUserId, profile, DiscardingAuthorizedClientRepository.refreshTokenOf(request));
			return;
		}
		try {
			String refreshToken = authService.socialLogin(profile, DiscardingAuthorizedClientRepository.refreshTokenOf(request),
					request.getHeader(HttpHeaders.USER_AGENT));
			response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(refreshToken).toString());
			response.sendRedirect(CALLBACK_PATH);
		}
		catch (BusinessException e) {
			String error = switch (e.getErrorCode()) {
				case ACCOUNT_SUSPENDED -> "suspended";
				case ADMIN_SOCIAL_NOT_ALLOWED -> "admin";
				default -> "social";
			};
			response.sendRedirect(SocialLoginFailureHandler.LOGIN_PATH + "?error=" + error);
		}
	}

	/** 마이페이지에서 시작한 연동. 이미 로그인한 상태이므로 새 토큰은 주지 않고 결과만 마이페이지로 알린다. */
	private void link(HttpServletResponse response, Long userId, SocialProfile profile, String providerRefreshToken)
			throws IOException {
		try {
			socialAccountService.link(userId, profile, providerRefreshToken);
			response.sendRedirect(MY_PAGE_PATH + "?linked=" + profile.provider().registrationId());
		}
		catch (BusinessException e) {
			String error = switch (e.getErrorCode()) {
				case SOCIAL_ACCOUNT_IN_USE -> "in-use";
				case SOCIAL_PROVIDER_ALREADY_LINKED -> "already-linked";
				case ADMIN_SOCIAL_NOT_ALLOWED -> "admin";
				default -> "unavailable";
			};
			response.sendRedirect(MY_PAGE_PATH + "?linkError=" + error);
		}
	}

}
