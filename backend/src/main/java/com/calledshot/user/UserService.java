package com.calledshot.user;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.calledshot.auth.RefreshTokenService;
import com.calledshot.auth.social.SocialAccountService;
import com.calledshot.auth.verification.EmailVerificationService;
import com.calledshot.auth.verification.VerificationPurpose;
import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.image.Image;
import com.calledshot.image.ImagePurpose;
import com.calledshot.image.ImageService;
import com.calledshot.image.ProcessedImage;
import com.calledshot.review.ReviewService;
import com.calledshot.user.dto.MeResponse;
import com.calledshot.user.dto.SignupRequest;
import com.calledshot.user.dto.SignupResponse;

@Service
@RequiredArgsConstructor
public class UserService {

	/** 프로필 사진은 작게 보이므로 긴 변 400px로 줄여 저장한다. */
	static final int PROFILE_IMAGE_MAX_EDGE = 400;

	/** 소셜 전용 계정이 탈퇴할 때 입력하는 확인 문구 */
	static final String WITHDRAW_CONFIRMATION = "소멸합니다";

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final UserAccessCache userAccessCache;
	private final RefreshTokenService refreshTokenService;
	private final EmailVerificationService emailVerificationService;
	private final ImageService imageService;
	private final SocialAccountService socialAccountService;
	private final ReviewService reviewService;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	/** 같은 이메일을 대소문자·공백만 다르게 여러 번 가입하지 못하도록 한 가지 형태로 맞춘다. */
	public static String normalizeEmail(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

	/**
	 * 인증 토큰을 쓰기 전에 닉네임부터 확인한다. 닉네임이 겹쳐 실패해도 토큰이 남아 있어
	 * 이메일 인증을 다시 하지 않고 닉네임만 바꿔 재시도할 수 있다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public SignupResponse signUp(SignupRequest request) {
		checkNotReserved(request.nickname());
		if (userRepository.existsByNickname(request.nickname())) {
			throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
		}
		String email = emailVerificationService.consume(request.verificationToken(), VerificationPurpose.SIGNUP);
		if (userRepository.existsByEmail(email)) {
			throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
		}
		LocalDateTime now = LocalDateTime.now(clock);
		User user = User.signUp(email, now, passwordEncoder.encode(request.password()), request.nickname(), Role.USER);
		user.agreeToTerms(TermsVersion.CURRENT, now);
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
				.map(this::meOf)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
	}

	@Transactional
	public MeResponse changeNickname(Long userId, String nickname) {
		User user = activeUser(userId);
		if (!user.getNickname().equals(nickname)) {
			checkNotReserved(nickname);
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
		return meOf(user);
	}

	/**
	 * 새 사진을 저장한 뒤 이전 사진을 지운다. 사진 처리는 DB 연결을 잡지 않도록 트랜잭션 밖에서 하고
	 * 그 전과 저장할 때 회원을 확인한다.
	 */
	public MeResponse changeProfileImage(Long userId, MultipartFile file) {
		transactionTemplate.executeWithoutResult(status -> activeUser(userId));
		ProcessedImage prepared = imageService.prepare(file, PROFILE_IMAGE_MAX_EDGE);
		return transactionTemplate.execute(status -> {
			User user = activeUser(userId);
			Image previous = user.getProfileImage();
			user.changeProfileImage(imageService.store(prepared, ImagePurpose.PROFILE, userId));
			if (previous != null) {
				imageService.delete(previous);
			}
			return meOf(user);
		});
	}

	@Transactional
	public void removeProfileImage(Long userId) {
		User user = activeUser(userId);
		removeProfileImage(user);
	}

	/** 외부 계정으로 처음 온 회원이 동의 화면에서 지금 판의 약관에 동의한다. */
	@Transactional
	public void agreeToTerms(Long userId) {
		activeUser(userId).agreeToTerms(TermsVersion.CURRENT, LocalDateTime.now(clock));
		userAccessCache.evict(userId);
	}

	/** 비밀번호를 바꾸면 모든 기기에서 로그아웃시킨다(비밀번호를 바꾸는 흔한 이유가 계정 도용 의심이기 때문이다). */
	@Transactional
	public void changePassword(Long userId, String currentPassword, String newPassword) {
		User user = activeUser(userId);
		checkPassword(user, currentPassword);
		user.changePassword(passwordEncoder.encode(newPassword));
		refreshTokenService.revokeAll(userId);
	}

	/**
	 * 이메일 인증으로 본인을 확인하고 비밀번호를 새로 정한다. 비밀번호 변경과 마찬가지로 모든 기기에서 로그아웃시킨다.
	 * 인증 뒤에 탈퇴해 주소가 비워진 회원은 찾을 수 없으므로 토큰 오류로 응답한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void resetPassword(String verificationToken, String newPassword) {
		String email = emailVerificationService.consume(verificationToken, VerificationPurpose.PASSWORD_RESET);
		// 관리자 비밀번호는 서버 명령으로만 바꾼다
		User user = userRepository.findByEmail(email)
				.filter(found -> found.getRole() != Role.ADMIN)
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_VERIFICATION_TOKEN));
		user.changePassword(passwordEncoder.encode(newPassword));
		refreshTokenService.revokeAll(user.getId());
	}

	/**
	 * 본인을 확인한 뒤 탈퇴시키고 모든 기기에서 로그아웃시킨다. 본인을 알아볼 수 있는 프로필 사진도 지운다.
	 * 비밀번호가 있는 계정은 비밀번호로 본인을 확인하고 소셜 전용 계정은 확인 문구로 확인한다.
	 * 소셜 연동도 끊으므로 같은 소셜 계정으로 다시 로그인하면 새 회원이 된다.
	 */
	@Transactional
	public void withdraw(Long userId, String password, String confirmation) {
		User user = activeUser(userId);
		if (user.getPasswordHash() != null) {
			checkPassword(user, password);
		}
		else if (!WITHDRAW_CONFIRMATION.equals(confirmation)) {
			throw new BusinessException(ErrorCode.WITHDRAW_CONFIRMATION_MISMATCH);
		}
		String email = user.getEmail();
		reviewService.discardUnpublishedOf(userId);
		removeProfileImage(user);
		user.withdraw(LocalDateTime.now(clock));
		refreshTokenService.revokeAll(userId);
		userAccessCache.evict(userId);
		// 아래 일괄 삭제 쿼리들은 영속성 컨텍스트를 비우므로 회원 변경이 먼저 반영(flush)되도록 마지막에 둔다.
		socialAccountService.unlinkAll(userId);
		if (email != null) {
			emailVerificationService.forget(email);
		}
	}

	private void removeProfileImage(User user) {
		Image image = user.getProfileImage();
		if (image != null) {
			user.changeProfileImage(null);
			imageService.delete(image);
		}
	}

	private MeResponse meOf(User user) {
		return MeResponse.from(user, socialAccountService.providersOf(user.getId()));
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
	public boolean nicknameExists(String nickname) {
		return userRepository.existsByNickname(nickname);
	}

	/** 관리자 별명(조율자 α 등)을 일반 회원이 흉내 내지 못하게 한다. */
	private static void checkNotReserved(String nickname) {
		if (nickname.contains(AdminCommand.NICKNAME_PREFIX.strip())) {
			throw new BusinessException(ErrorCode.RESERVED_NICKNAME);
		}
	}

}
