package com.calledshot.auth;

import java.time.Duration;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.calledshot.global.security.JwtProperties;

/**
 * Refresh 토큰 쿠키. 자바스크립트가 읽지 못하게(HttpOnly) HTTPS로만(Secure)
 * 다른 사이트에서 보낸 요청에는 실리지 않게(SameSite=Strict) 인증 API로 갈 때만(Path=/api/auth) 보낸다.
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookie {

	public static final String NAME = "refresh_token";
	private static final String PATH = "/api/auth";

	private final JwtProperties jwtProperties;

	public ResponseCookie create(String rawToken) {
		return base(rawToken).maxAge(jwtProperties.refreshTokenTtl()).build();
	}

	/** 브라우저에 남은 쿠키를 지우게 하는 만료 쿠키. */
	public ResponseCookie expire() {
		return base("").maxAge(Duration.ZERO).build();
	}

	private ResponseCookie.ResponseCookieBuilder base(String value) {
		return ResponseCookie.from(NAME, value)
				.httpOnly(true)
				.secure(true)
				.sameSite("Strict")
				.path(PATH);
	}

}
