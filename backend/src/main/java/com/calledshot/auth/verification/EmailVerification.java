package com.calledshot.auth.verification;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 이메일 인증 한 건. 메일로 보낸 6자리 코드를 확인하면 가입·비밀번호 재설정에 한 번 쓸 수 있는 인증 토큰을 발급한다.
 * 코드와 토큰은 원문 대신 SHA-256 해시로만 저장한다.
 */
@Getter
@Entity
@Table(name = "email_verification")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmailVerification {

	public static final int MAX_ATTEMPTS = 5;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 100)
	private String email;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private VerificationPurpose purpose;

	@Column(name = "code_hash", nullable = false, length = 64)
	private String codeHash;

	@Column(name = "expires_at", nullable = false)
	private LocalDateTime expiresAt;

	@Column(name = "attempt_count", nullable = false)
	private int attemptCount;

	@Column(name = "verified_at")
	private LocalDateTime verifiedAt;

	@Column(name = "token_hash", length = 64, unique = true)
	private String tokenHash;

	@Column(name = "token_expires_at")
	private LocalDateTime tokenExpiresAt;

	@Column(name = "used_at")
	private LocalDateTime usedAt;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public static EmailVerification issue(String email, VerificationPurpose purpose, String codeHash,
			LocalDateTime expiresAt) {
		EmailVerification verification = new EmailVerification();
		verification.email = email;
		verification.purpose = purpose;
		verification.codeHash = codeHash;
		verification.expiresAt = expiresAt;
		return verification;
	}

	/** 아직 코드를 받아 줄 수 있는가(만료 전·시도 횟수 남음·아직 확인 전). */
	public boolean acceptsCodeAt(LocalDateTime now) {
		return verifiedAt == null && attemptCount < MAX_ATTEMPTS && expiresAt.isAfter(now);
	}

	public void recordFailedAttempt() {
		attemptCount++;
	}

	public void verify(LocalDateTime now, String tokenHash, LocalDateTime tokenExpiresAt) {
		this.verifiedAt = now;
		this.tokenHash = tokenHash;
		this.tokenExpiresAt = tokenExpiresAt;
	}

	public boolean tokenUsableAt(LocalDateTime now) {
		return usedAt == null && tokenExpiresAt != null && tokenExpiresAt.isAfter(now);
	}

	public void markTokenUsed(LocalDateTime now) {
		this.usedAt = now;
	}

}
