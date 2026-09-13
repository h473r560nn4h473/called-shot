package com.calledshot.auth.social;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * 제공자 쪽 실패(사용자가 동의 거부·state 불일치·사용자 정보 조회 실패 등). 원인은 기록만 하고 화면에는 공통 오류로 알린다.
 */
@Slf4j
@Component
public class SocialLoginFailureHandler implements AuthenticationFailureHandler {

	static final String LOGIN_PATH = "/login";

	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException {
		log.info("소셜 로그인 실패: {}", exception.getMessage());
		response.sendRedirect(LOGIN_PATH + "?error=social");
	}

}
