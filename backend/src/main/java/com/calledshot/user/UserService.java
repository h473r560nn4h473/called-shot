package com.calledshot.user;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.auth.RefreshTokenService;
import com.calledshot.global.config.AppProperties;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.user.dto.MeResponse;
import com.calledshot.user.dto.SignupRequest;
import com.calledshot.user.dto.SignupResponse;

@Service
@RequiredArgsConstructor
public class UserService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final AppProperties appProperties;
	private final RefreshTokenService refreshTokenService;
	private final Clock clock;

	/** 같은 이메일을 대소문자·공백만 다르게 여러 번 가입하지 못하도록 한 가지 형태로 맞춘다. */
	public static String normalizeEmail(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

	@Transactional
	public SignupResponse signUp(SignupRequest request) {
		String email = normalizeEmail(request.email());
		if (userRepository.existsByEmail(email)) {
			throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
		}
		if (userRepository.existsByNickname(request.nickname())) {
			throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
		}
		User user = User.signUp(email, passwordEncoder.encode(request.password()), request.nickname(), roleFor(email));
		try {
			return SignupResponse.from(userRepository.saveAndFlush(user));
		}
		catch (DataIntegrityViolationException e) {
			// 위의 중복 확인과 저장 사이에 다른 요청이 같은 값으로 먼저 가입한 경우
			throw new BusinessException(
					userRepository.existsByEmail(email) ? ErrorCode.DUPLICATE_EMAIL : ErrorCode.DUPLICATE_NICKNAME);
		}
	}

	/** 토큰은 아직 유효해도 그 사이 탈퇴·정지됐을 수 있으므로 DB의 현재 상태를 다시 확인한다. */
	@Transactional(readOnly = true)
	public MeResponse getMe(Long userId) {
		return userRepository.findById(userId)
				.filter(User::isActive)
				.map(MeResponse::from)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
	}

	@Transactional
	public MeResponse changeNickname(Long userId, String nickname) {
		User user = activeUser(userId);
		if (!user.getNickname().equals(nickname)) {
			if (userRepository.existsByNickname(nickname)) {
				throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
			}
			user.changeNickname(nickname);
			try {
				userRepository.flush();
			}
			catch (DataIntegrityViolationException e) {
				throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
			}
		}
		return MeResponse.from(user);
	}

	/** 비밀번호를 바꾸면 모든 기기에서 로그아웃시킨다(비밀번호를 바꾸는 흔한 이유가 계정 도용 의심이기 때문이다). */
	@Transactional
	public void changePassword(Long userId, String currentPassword, String newPassword) {
		User user = activeUser(userId);
		checkPassword(user, currentPassword);
		user.changePassword(passwordEncoder.encode(newPassword));
		refreshTokenService.revokeAll(userId);
	}

	/** 비밀번호로 본인을 확인한 뒤 탈퇴시키고 모든 기기에서 로그아웃시킨다. */
	@Transactional
	public void withdraw(Long userId, String password) {
		User user = activeUser(userId);
		checkPassword(user, password);
		user.withdraw(LocalDateTime.now(clock));
		refreshTokenService.revokeAll(userId);
	}

	private User activeUser(Long userId) {
		return userRepository.findById(userId)
				.filter(User::isActive)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
	}

	private void checkPassword(User user, String rawPassword) {
		if (user.getPasswordHash() == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
			throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
		}
	}

	@Transactional(readOnly = true)
	public boolean exists(String email, String nickname) {
		if (email != null && !email.isBlank()) {
			return userRepository.existsByEmail(normalizeEmail(email));
		}
		if (nickname != null && !nickname.isBlank()) {
			return userRepository.existsByNickname(nickname);
		}
		throw new BusinessException(ErrorCode.INVALID_INPUT, "email 또는 nickname 중 하나를 입력해 주세요.");
	}

	private Role roleFor(String email) {
		String adminEmail = appProperties.adminEmail();
		boolean isAdmin = adminEmail != null && !adminEmail.isBlank() && normalizeEmail(adminEmail).equals(email);
		return isAdmin ? Role.ADMIN : Role.USER;
	}

}
