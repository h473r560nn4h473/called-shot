package com.calledshot.auth;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.calledshot.auth.dto.LoginRequest;
import com.calledshot.auth.dto.PasswordResetRequest;
import com.calledshot.auth.dto.TokenResponse;
import com.calledshot.auth.social.SignedCookieAuthorizationRequestRepository;
import com.calledshot.user.UserService;

/** Access 토큰은 응답 본문으로 주고 Refresh 토큰은 HttpOnly 쿠키로 준다. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;
	private final RefreshTokenCookie refreshTokenCookie;
	private final UserService userService;

	@PostMapping("/login")
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request,
			@RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
		return withRefreshCookie(authService.login(request, userAgent));
	}

	@PostMapping("/reissue")
	public ResponseEntity<TokenResponse> reissue(
			@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
		return withRefreshCookie(authService.reissue(refreshToken));
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(
			@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
		authService.logout(refreshToken);
		// 공용 PC에서 시작만 하고 끝내지 않은 소셜 연동을 다음 사람이 이어 가지 못하게 함께 지운다.
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
				.header(HttpHeaders.SET_COOKIE, SignedCookieAuthorizationRequestRepository.expiredCookie().toString())
				.build();
	}

	/** 다시 로그인해야 하므로 이 브라우저에 남은 Refresh 토큰 쿠키도 지운다. */
	@PostMapping("/password-reset")
	public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
		userService.resetPassword(request.verificationToken(), request.newPassword());
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
				.build();
	}

	private ResponseEntity<TokenResponse> withRefreshCookie(IssuedTokens tokens) {
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(tokens.refreshToken()).toString())
				.body(tokens.body());
	}

}
