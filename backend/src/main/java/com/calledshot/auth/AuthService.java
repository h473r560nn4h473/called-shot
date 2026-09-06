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

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final Clock clock;

	/**
	 * 이메일이 없든 비밀번호가 틀리든 같은 응답을 준다. 어느 쪽인지 알려 주면 가입된 이메일을 알아낼 수 있기 때문이다.
	 * 비밀번호를 확인한 뒤에야 정지 여부를 알려 준다(비밀번호를 모르는 사람에게 계정 상태를 드러내지 않는다).
	 */
	@Transactional
	public TokenResponse login(LoginRequest request) {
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

		return new TokenResponse(jwtProvider.createAccessToken(user.getId(), user.getRole()),
				jwtProvider.accessTokenTtlSeconds());
	}

}
