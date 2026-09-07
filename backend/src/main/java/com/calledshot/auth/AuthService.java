package com.calledshot.auth;

import java.time.Clock;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.auth.dto.LoginRequest;
import com.calledshot.auth.dto.TokenResponse;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.JwtProvider;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;
import com.calledshot.user.UserService;
import com.calledshot.user.UserStatus;

@Service
@RequiredArgsConstructor
public class AuthService {

	private static final int DEVICE_INFO_MAX_LENGTH = 200;

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final RefreshTokenService refreshTokenService;
	private final Clock clock;

	/**
	 * 이메일이 없든 비밀번호가 틀리든 같은 응답을 준다. 어느 쪽인지 알려 주면 가입된 이메일을 알아낼 수 있기 때문이다.
	 * 비밀번호를 확인한 뒤에야 정지 여부를 알려 준다(비밀번호를 모르는 사람에게 계정 상태를 드러내지 않는다).
	 */
	@Transactional
	public IssuedTokens login(LoginRequest request, String userAgent) {
		User user = userRepository.findByEmail(UserService.normalizeEmail(request.email()))
				.filter(found -> found.getStatus() != UserStatus.WITHDRAWN)
				.filter(found -> found.getPasswordHash() != null)
				.filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

		LocalDateTime now = LocalDateTime.now(clock);
		if (user.isSuspendedAt(now)) {
			throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
		}
		user.liftExpiredSuspension(now);

		return new IssuedTokens(accessTokenFor(user), refreshTokenService.issue(user.getId(), deviceInfo(userAgent)));
	}

	/**
	 * Refresh 토큰을 새것으로 바꾸고 새 Access 토큰을 준다. 그 사이 탈퇴·정지된 회원이면 모든 기기에서 로그아웃시킨다.
	 * 그 처리(토큰 삭제)가 예외와 함께 되돌려지지 않도록 BusinessException에서는 롤백하지 않는다.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public IssuedTokens reissue(String rawRefreshToken) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);
		User user = userRepository.findById(rotation.userId())
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));
		user.liftExpiredSuspension(LocalDateTime.now(clock));
		if (!user.isActive()) {
			refreshTokenService.revokeAll(user.getId());
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		return new IssuedTokens(accessTokenFor(user), rotation.newRawToken());
	}

	/** 현재 기기만 로그아웃한다. 쿠키가 없거나 이미 무효한 토큰이어도 조용히 끝낸다. */
	@Transactional
	public void logout(String rawRefreshToken) {
		if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
			refreshTokenService.revokeFamilyOf(rawRefreshToken);
		}
	}

	private TokenResponse accessTokenFor(User user) {
		return new TokenResponse(jwtProvider.createAccessToken(user.getId(), user.getRole()),
				jwtProvider.accessTokenTtlSeconds());
	}

	private String deviceInfo(String userAgent) {
		if (userAgent == null) {
			return null;
		}
		return userAgent.length() > DEVICE_INFO_MAX_LENGTH ? userAgent.substring(0, DEVICE_INFO_MAX_LENGTH) : userAgent;
	}

}
