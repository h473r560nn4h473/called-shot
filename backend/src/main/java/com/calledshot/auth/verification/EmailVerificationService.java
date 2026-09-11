package com.calledshot.auth.verification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.SecureTokens;
import com.calledshot.mail.MailDispatcher;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;
import com.calledshot.user.UserService;

/**
 * 이메일 인증. 요청 → 메일로 받은 6자리 코드 확인 → 인증 토큰 발급 → 가입·비밀번호 재설정에서 토큰 사용 순서로 쓴다.
 * 가입 여부를 응답으로 알 수 없도록 요청은 어떤 경우든 같은 응답을 주고 차이는 메일 내용으로만 둔다.
 */
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

	static final Duration CODE_TTL = Duration.ofMinutes(10);
	static final Duration TOKEN_TTL = Duration.ofMinutes(30);

	static final String SUBJECT_PREFIX = "[called-shot] ";

	private final EmailVerificationRepository verificationRepository;
	private final UserRepository userRepository;
	private final MailDispatcher mailDispatcher;
	private final Clock clock;

	@Transactional
	public void request(String rawEmail, VerificationPurpose purpose) {
		String email = UserService.normalizeEmail(rawEmail);
		Optional<User> user = userRepository.findByEmail(email);
		switch (purpose) {
			case SIGNUP -> {
				if (user.isPresent()) {
					// 이미 가입된 주소면 코드 대신 안내 메일을 보낸다. 주소 주인만 이 사실을 알게 된다.
					mailDispatcher.dispatch(email, SUBJECT_PREFIX + "이미 가입된 이메일입니다",
							"이 이메일은 이미 가입된 계정입니다. 비밀번호가 기억나지 않으면 비밀번호 재설정을 이용해 주세요.\n"
									+ "직접 요청하지 않았다면 이 메일은 무시해도 됩니다.");
					return;
				}
				sendCode(email, purpose, "회원가입 인증코드");
			}
			case PASSWORD_RESET -> {
				// 비밀번호로 가입한 회원에게만 보낸다. 없는 주소에는 아무것도 보내지 않는다.
				if (user.isPresent() && user.get().getPasswordHash() != null) {
					sendCode(email, purpose, "비밀번호 재설정 인증코드");
				}
			}
		}
	}

	/**
	 * 코드를 확인하고 인증 토큰을 돌려준다. 요청이 없음·만료·횟수 초과·코드 틀림은 모두 같은 오류로 응답한다.
	 * 틀린 횟수는 오류를 던진 뒤에도 남아야 하므로 BusinessException 으로는 롤백하지 않는다.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public String confirm(String rawEmail, VerificationPurpose purpose, String code) {
		LocalDateTime now = LocalDateTime.now(clock);
		EmailVerification verification = verificationRepository
				.findTopByEmailAndPurposeOrderByIdDesc(UserService.normalizeEmail(rawEmail), purpose)
				.filter(found -> found.acceptsCodeAt(now))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_VERIFICATION_CODE));

		if (!verification.getCodeHash().equals(SecureTokens.sha256Hex(code))) {
			verification.recordFailedAttempt();
			throw new BusinessException(ErrorCode.INVALID_VERIFICATION_CODE);
		}

		String token = SecureTokens.newToken();
		verification.verify(now, SecureTokens.sha256Hex(token), now.plus(TOKEN_TTL));
		return token;
	}

	/** 인증 토큰을 한 번 쓰고 인증된 이메일을 돌려준다. 다른 용도로 발급된 토큰은 받지 않는다. */
	@Transactional
	public String consume(String token, VerificationPurpose purpose) {
		LocalDateTime now = LocalDateTime.now(clock);
		EmailVerification verification = Optional.ofNullable(token)
				.flatMap(value -> verificationRepository.findByTokenHash(SecureTokens.sha256Hex(value)))
				.filter(found -> found.getPurpose() == purpose && found.tokenUsableAt(now))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_VERIFICATION_TOKEN));
		verification.markTokenUsed(now);
		return verification.getEmail();
	}

	private void sendCode(String email, VerificationPurpose purpose, String title) {
		String code = SecureTokens.newSixDigitCode();
		// 새로 요청하면 이전 코드는 더 이상 쓸 수 없다.
		verificationRepository.deleteByEmailAndPurpose(email, purpose);
		verificationRepository.save(EmailVerification.issue(email, purpose, SecureTokens.sha256Hex(code),
				LocalDateTime.now(clock).plus(CODE_TTL)));
		mailDispatcher.dispatch(email, SUBJECT_PREFIX + title,
				"인증코드: " + code + "\n" + CODE_TTL.toMinutes() + "분 안에 입력해 주세요.\n"
						+ "직접 요청하지 않았다면 이 메일은 무시해도 됩니다.");
	}

}
