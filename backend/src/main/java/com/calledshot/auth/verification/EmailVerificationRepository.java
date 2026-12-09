package com.calledshot.auth.verification;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상태를 바꾸는 쿼리는 모두 "아직 바뀌지 않았을 때만" 바꾸는 조건부 UPDATE다.
 * 같은 행을 동시에 바꾸려는 요청 중 하나만 1행을 바꾸고 나머지는 0행을 보고 실패로 처리한다.
 */
public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

	Optional<EmailVerification> findTopByEmailAndPurposeAndClientKeyOrderByIdDesc(String email, VerificationPurpose purpose,
			String clientKey);

	Optional<EmailVerification> findByTokenHash(String tokenHash);

	/** 이 표로 받은 이 주소·용도의 마지막 행. 같은 브라우저가 다시 요청하면 앞 행에도 같은 표가 있으므로 마지막 것만 본다. */
	Optional<EmailVerification> findTopByTicketHashAndEmailAndPurposeOrderByIdDesc(String ticketHash, String email,
			VerificationPurpose purpose);

	/** 만료 시각이 기준보다 늦은 건수. 코드 유효시간이 일정하므로 "기준 시각 이후 발급된 건수"와 같다. */
	long countByEmailAndPurposeAndExpiresAtAfter(String email, VerificationPurpose purpose, LocalDateTime expiresAfter);

	/** 위와 같지만 같은 접속 IP 가 이 주소·용도로 받은 것만 센다. */
	long countByEmailAndPurposeAndClientKeyAndExpiresAtAfter(String email, VerificationPurpose purpose, String clientKey,
			LocalDateTime expiresAfter);

	/** 위와 같지만 주소·용도와 상관없이 같은 접속 IP 에서 발급된 것을 센다. */
	long countByClientKeyAndExpiresAtAfter(String clientKey, LocalDateTime expiresAfter);

	/** 위와 같지만 서비스 전체에서 발급된 것을 센다. */
	long countByExpiresAtAfter(LocalDateTime expiresAfter);

	/** 새 코드를 발급하기 전에 같은 IP 가 받은 이전 코드·토큰을 못 쓰게 만든다. 행은 발급 횟수를 세려고 남겨 둔다. */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE EmailVerification v SET v.usedAt = :now"
			+ " WHERE v.email = :email AND v.purpose = :purpose AND v.clientKey = :clientKey AND v.usedAt IS NULL")
	int retireAll(String email, VerificationPurpose purpose, String clientKey, LocalDateTime now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE EmailVerification v SET v.attemptCount = v.attemptCount + 1"
			+ " WHERE v.id = :id AND v.attemptCount < :maxAttempts")
	int recordFailedAttempt(Long id, int maxAttempts);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE EmailVerification v"
			+ " SET v.verifiedAt = :now, v.tokenHash = :tokenHash, v.tokenExpiresAt = :tokenExpiresAt"
			+ " WHERE v.id = :id AND v.verifiedAt IS NULL AND v.usedAt IS NULL"
			+ " AND v.attemptCount < :maxAttempts AND v.expiresAt > :now")
	int verifyIfPending(Long id, LocalDateTime now, String tokenHash, LocalDateTime tokenExpiresAt, int maxAttempts);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE EmailVerification v SET v.usedAt = :now WHERE v.id = :id AND v.usedAt IS NULL")
	int markUsedIfNotYet(Long id, LocalDateTime now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("DELETE FROM EmailVerification v WHERE v.email = :email")
	void deleteByEmail(String email);

	/** 기준보다 먼저 만든 인증 기록을 한 번에 최대 1000개 지운다(지운 수를 돌려준다). */
	@Transactional
	@Modifying
	@Query(value = "DELETE FROM email_verification WHERE created_at < :cutoff LIMIT 1000", nativeQuery = true)
	int deleteCreatedBefore(LocalDateTime cutoff);

}
