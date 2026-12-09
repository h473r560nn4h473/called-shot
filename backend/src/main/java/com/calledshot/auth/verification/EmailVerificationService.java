package com.calledshot.auth.verification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.SecureTokens;
import com.calledshot.mail.MailDispatcher;
import com.calledshot.user.Role;
import com.calledshot.user.User;
import com.calledshot.user.UserRepository;
import com.calledshot.user.UserService;

/**
 * 이메일 인증. 요청 → 메일로 받은 6자리 코드 확인 → 인증 토큰 발급 → 가입·비밀번호 재설정에서 토큰 사용 순서로 쓴다.
 *
 * <p>코드는 요청한 브라우저가 받은 표(쿠키)로만 확인한다. 남이 내 주소로 틀린 코드를 넣어도 내 코드의 틀린 횟수는 늘지 않는다.
 *
 * <p>가입 여부를 알 수 없게 하려고 요청은 가입 여부와 상관없이 똑같이 코드를 발급·저장하고 메일 내용만 달리한다
 * (가입된 주소로 가입 요청 → 안내 메일. 없는 주소로 재설정 요청 → 메일 없음. 이때 발급된 코드는 아무도 모른다).
 *
 * <p>같은 행을 동시에 바꾸는 요청(버튼 두 번 누르기 등)이 있어 READ COMMITTED + 조건부 UPDATE로 처리한다.
 * MariaDB 기본 격리 수준(스냅샷)에서는 늦게 온 쪽이 오류(1020)로 500이 된다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

	static final Duration CODE_TTL = Duration.ofMinutes(10);
	static final Duration TOKEN_TTL = Duration.ofMinutes(30);
	/** 다시 요청할 수 있기까지 기다리는 시간 */
	static final Duration RESEND_INTERVAL = Duration.ofMinutes(1);
	/**
	 * 여러 IP 를 합친 한 주소·용도의 지난 24시간 상한. 요청할 때마다 틀린 횟수가 새로 시작되므로
	 * 한 주소로 가는 메일과 맞혀 볼 수 있는 총 횟수(하루 10 x 5번)를 이것으로 묶는다.
	 */
	static final int MAX_CODES_PER_DAY_PER_EMAIL = 10;
	/**
	 * 같은 IP 가 한 주소·용도에 보태는 지난 24시간 상한. 없으면 IP 하나가 시간을 나눠 위 하루 몫을 다 써서
	 * 그 주소의 가입·비밀번호 찾기를 매일 막을 수 있다. 이것이 있으면 한 주소를 막는 데 서로 다른 IP 4개가 든다.
	 */
	static final int MAX_CODES_PER_DAY_PER_EMAIL_AND_CLIENT = 3;
	/**
	 * 같은 IP(IPv6 는 /64)에서 주소·용도와 상관없이 한 시간에 발급하는 코드 수 상한.
	 * 주소마다 세는 한도만 있으면 IP 하나가 서로 다른 주소로 메일 계정의 하루 한도를 채울 수 있다.
	 * IP 하나는 하루 72건까지라 혼자서는 전체 상한을 채우지 못한다. 남의 IP 에서 온 요청은 내 몫을 쓰지 않는다.
	 */
	static final int MAX_CODES_PER_HOUR_PER_CLIENT = 3;
	/** 서비스 전체의 지난 24시간 상한. 보내는 Gmail 일반 계정의 하루 500통에 닿아 메일이 막히거나 계정이 제재받지 않게 한다. */
	static final int MAX_CODES_PER_DAY = 450;

	static final String SUBJECT_PREFIX = "[Called Shot] ";

	private final EmailVerificationRepository verificationRepository;
	private final UserRepository userRepository;
	private final MailDispatcher mailDispatcher;
	private final Clock clock;
	// 전체 상한 경고를 마지막으로 남긴 시각
	private final AtomicReference<LocalDateTime> dailyLimitWarnedAt = new AtomicReference<>();

	/** 너무 자주 요청하면 아무것도 하지 않는다. 응답은 똑같으므로 요청한 쪽은 구분할 수 없다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void request(String rawEmail, VerificationPurpose purpose, String ticketHash, String clientKey) {
		String email = UserService.normalizeEmail(rawEmail);
		LocalDateTime now = LocalDateTime.now(clock);
		if (tooManyRequests(email, purpose, clientKey, now)) {
			return;
		}
		String code = SecureTokens.newSixDigitCode();
		// 같은 IP 가 앞서 받은 코드만 무효로 한다. 남의 요청이 내 코드를 무효로 만들지 못하게 한다.
		verificationRepository.retireAll(email, purpose, clientKey, now);
		verificationRepository.save(EmailVerification.issue(email, purpose, SecureTokens.sha256Hex(code),
				now.plus(CODE_TTL), ticketHash, clientKey));

		Optional<User> user = userRepository.findByEmail(email);
		switch (purpose) {
			case SIGNUP -> {
				if (user.isPresent()) {
					// 이미 가입된 주소면 코드 대신 안내 메일을 보낸다. 주소 주인만 이 사실을 알게 된다.
					mailDispatcher.dispatch(email, SUBJECT_PREFIX + "이미 가입된 전자우편입니다",
							"이 전자우편은 이미 가입된 계정입니다. 비밀번호가 기억나지 않으면 점등 화면의 성좌 회상을 이용해 주세요.\n"
									+ "직접 요청하지 않았다면 이 메일은 무시해도 됩니다.");
				}
				else {
					sendCode(email, code, "성좌 등록 인증코드");
				}
			}
			case PASSWORD_RESET -> {
				// 비밀번호로 가입한 회원에게만 보낸다. 없는 주소와 관리자 주소(비밀번호는 서버 명령으로만 바꿈)에는 아무것도 보내지 않는다.
				if (user.isPresent() && user.get().getPasswordHash() != null && user.get().getRole() != Role.ADMIN) {
					sendCode(email, code, "성좌 회상 인증코드");
				}
			}
		}
	}

	/**
	 * 코드를 확인하고 인증 토큰을 돌려준다. 표가 없거나 다른 주소·용도의 표·요청 없음·만료·횟수 초과·코드 틀림은 모두 같은 오류로 응답한다.
	 * 틀린 횟수는 오류를 던진 뒤에도 남아야 하므로 BusinessException 으로는 롤백하지 않는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED, noRollbackFor = BusinessException.class)
	public String confirm(String rawEmail, VerificationPurpose purpose, String code, String ticketHash) {
		LocalDateTime now = LocalDateTime.now(clock);
		String email = UserService.normalizeEmail(rawEmail);
		EmailVerification verification = Optional.ofNullable(ticketHash)
				.flatMap(ticket -> verificationRepository.findTopByTicketHashAndEmailAndPurposeOrderByIdDesc(ticket, email, purpose))
				.filter(found -> found.acceptsCodeAt(now))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_VERIFICATION_CODE));

		if (!verification.getCodeHash().equals(SecureTokens.sha256Hex(code))) {
			verificationRepository.recordFailedAttempt(verification.getId(), EmailVerification.MAX_ATTEMPTS);
			throw new BusinessException(ErrorCode.INVALID_VERIFICATION_CODE);
		}

		String token = SecureTokens.newToken();
		// 그 사이 다른 요청이 먼저 확인했거나 틀린 횟수가 다 찼으면 0행이 바뀐다.
		int verified = verificationRepository.verifyIfPending(verification.getId(), now,
				SecureTokens.sha256Hex(token), now.plus(TOKEN_TTL), EmailVerification.MAX_ATTEMPTS);
		if (verified == 0) {
			throw new BusinessException(ErrorCode.INVALID_VERIFICATION_CODE);
		}
		return token;
	}

	/**
	 * 인증 토큰을 한 번 쓰고 인증된 이메일을 돌려준다. 다른 용도로 발급된 토큰은 받지 않는다.
	 * 호출하는 쪽(가입·비밀번호 재설정)의 트랜잭션도 READ COMMITTED 여야 조건부 UPDATE가 제대로 동작한다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public String consume(String token, VerificationPurpose purpose) {
		LocalDateTime now = LocalDateTime.now(clock);
		EmailVerification verification = Optional.ofNullable(token)
				.flatMap(value -> verificationRepository.findByTokenHash(SecureTokens.sha256Hex(value)))
				.filter(found -> found.getPurpose() == purpose && found.tokenUsableAt(now))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_VERIFICATION_TOKEN));
		if (verificationRepository.markUsedIfNotYet(verification.getId(), now) == 0) {
			throw new BusinessException(ErrorCode.INVALID_VERIFICATION_TOKEN);
		}
		return verification.getEmail();
	}

	/** 탈퇴한 회원의 이메일 주소가 인증 기록에 남지 않게 지운다. */
	@Transactional
	public void forget(String email) {
		verificationRepository.deleteByEmail(email);
	}

	private boolean tooManyRequests(String email, VerificationPurpose purpose, String clientKey, LocalDateTime now) {
		boolean tooSoon = verificationRepository.findTopByEmailAndPurposeAndClientKeyOrderByIdDesc(email, purpose, clientKey)
				.filter(latest -> latest.issuedAt(CODE_TTL).isAfter(now.minus(RESEND_INTERVAL)))
				.isPresent();
		LocalDateTime lastHour = issuedSince(now.minusHours(1));
		LocalDateTime lastDay = issuedSince(now.minusHours(24));
		return tooSoon
				|| verificationRepository.countByClientKeyAndExpiresAtAfter(clientKey, lastHour) >= MAX_CODES_PER_HOUR_PER_CLIENT
				|| verificationRepository.countByEmailAndPurposeAndClientKeyAndExpiresAtAfter(email, purpose, clientKey, lastDay)
						>= MAX_CODES_PER_DAY_PER_EMAIL_AND_CLIENT
				|| verificationRepository.countByEmailAndPurposeAndExpiresAtAfter(email, purpose, lastDay) >= MAX_CODES_PER_DAY_PER_EMAIL
				|| overDailyLimit(now);
	}

	/** 서비스 전체 상한에 걸렸는가. 걸리면 운영자가 알 수 있게 경고를 남기되 공격 중 기록이 쌓이지 않게 한 시간에 한 번만 남긴다. */
	private boolean overDailyLimit(LocalDateTime now) {
		if (verificationRepository.countByExpiresAtAfter(issuedSince(now.minusHours(24))) < MAX_CODES_PER_DAY) {
			return false;
		}
		LocalDateTime warnedAt = dailyLimitWarnedAt.get();
		if ((warnedAt == null || !now.isBefore(warnedAt.plusHours(1))) && dailyLimitWarnedAt.compareAndSet(warnedAt, now)) {
			log.warn("인증 메일 하루 상한 {}건에 걸려 보내지 않습니다", MAX_CODES_PER_DAY);
		}
		return true;
	}

	/** 그 시각 뒤에 발급된 행을 세는 만료 시각 기준. 코드 유효시간이 일정하므로 만료 시각으로 센다. */
	private static LocalDateTime issuedSince(LocalDateTime since) {
		return since.plus(CODE_TTL);
	}

	private void sendCode(String email, String code, String title) {
		mailDispatcher.dispatch(email, SUBJECT_PREFIX + title,
				"인증코드: " + code + "\n" + CODE_TTL.toMinutes() + "분 안에 입력해 주세요.\n"
						+ "직접 요청하지 않았다면 이 메일은 무시해도 됩니다.");
	}

}
