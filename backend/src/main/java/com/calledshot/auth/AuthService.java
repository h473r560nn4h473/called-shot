package com.calledshot.auth;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.auth.dto.LoginRequest;
import com.calledshot.auth.dto.TokenResponse;
import com.calledshot.auth.social.SocialAccountService;
import com.calledshot.auth.social.SocialProfile;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.JwtProvider;
import com.calledshot.user.Role;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;
import com.calledshot.user.UserService;
import com.calledshot.user.UserStatus;

@Service
public class AuthService {

	private static final int DEVICE_INFO_MAX_LENGTH = 200;

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final RefreshTokenService refreshTokenService;
	private final SocialAccountService socialAccountService;
	private final Clock clock;
	// 없는 이메일로 로그인할 때도 비교할 가짜 해시. 실제 회원 비밀번호와는 아무 관계가 없다.
	private final String dummyPasswordHash;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtProvider jwtProvider,
			RefreshTokenService refreshTokenService, SocialAccountService socialAccountService, Clock clock) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
		this.refreshTokenService = refreshTokenService;
		this.socialAccountService = socialAccountService;
		this.clock = clock;
		this.dummyPasswordHash = passwordEncoder.encode("timing-dummy-password-1");
	}

	/**
	 * 로그인 응답의 내용과 걸리는 시간만으로는 "이메일이 없음"과 "비밀번호가 틀림"을 구분할 수 없게 한다.
	 * 그래서 이메일이 없어도 가짜 해시와 한 번 비교해 BCrypt 비교 시간을 똑같이 쓴다.
	 * 비밀번호를 확인한 뒤에야 정지 여부를 알려 준다(비밀번호를 모르는 사람에게 계정 상태를 드러내지 않는다).
	 */
	@Transactional
	public IssuedTokens login(LoginRequest request, String userAgent) {
		Optional<User> found = userRepository.findByEmail(UserService.normalizeEmail(request.email()))
				.filter(candidate -> candidate.getStatus() != UserStatus.WITHDRAWN)
				.filter(candidate -> candidate.getPasswordHash() != null);
		String hash = found.map(User::getPasswordHash).orElse(dummyPasswordHash);
		boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
		if (found.isEmpty() || !passwordMatches) {
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		User user = found.get();

		LocalDateTime now = LocalDateTime.now(clock);
		if (user.isSuspendedAt(now)) {
			throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
		}
		user.liftExpiredSuspension(now);

		return new IssuedTokens(accessTokenFor(user), refreshTokenService.issue(user.getId(), deviceInfo(userAgent)));
	}

	/**
	 * 소셜 로그인. 처음 보는 소셜 계정이면 회원을 새로 만든다.
	 * Access 토큰은 돌려주지 않는다. 브라우저 이동 중이라 응답 본문으로 줄 수 없고 URL에 실으면 기록에 남기 때문이다.
	 * 프론트는 Refresh 쿠키로 재발급을 불러 Access 토큰을 받는다.
	 */
	@Transactional
	public String socialLogin(SocialProfile profile, String providerRefreshToken, String userAgent) {
		User user = socialAccountService.findOrRegister(profile, providerRefreshToken);
		if (user.getRole() == Role.ADMIN) {
			throw new BusinessException(ErrorCode.ADMIN_SOCIAL_NOT_ALLOWED);
		}
		LocalDateTime now = LocalDateTime.now(clock);
		if (user.isSuspendedAt(now)) {
			throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
		}
		user.liftExpiredSuspension(now);
		if (!user.isActive()) {
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		return refreshTokenService.issue(user.getId(), deviceInfo(userAgent));
	}

	/**
	 * Refresh 토큰을 새것으로 바꾸고 새 Access 토큰을 준다. 그 사이 탈퇴·정지된 회원이면 모든 기기에서 로그아웃시킨다.
	 * BusinessException에서 롤백하지 않는 이유는 두 가지다.
	 * 1) 탈퇴·정지 회원의 토큰 삭제가 예외와 함께 되돌려지지 않게 한다.
	 * 2) rotate()가 이 트랜잭션에 합류하므로 재사용 감지로 지운 토큰 묶음도 여기서 되돌려지면 안 된다.
	 * 격리 수준은 rotate()와 같은 이유로 READ COMMITTED(합류한 쪽은 바깥 트랜잭션의 설정을 따른다).
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED, noRollbackFor = BusinessException.class)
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
