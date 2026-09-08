package com.calledshot.auth;

import java.time.Duration;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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
 * Refresh 토큰 한 개. 원문은 저장하지 않고 SHA-256 해시만 둔다.
 * 같은 로그인(기기)에서 회전돼 이어지는 토큰들은 같은 familyId를 가진다.
 */
@Getter
@Entity
@Table(name = "refresh_token")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "family_id", nullable = false, length = 36)
	private String familyId;

	@Column(name = "token_hash", nullable = false, unique = true, length = 64)
	private String tokenHash;

	@Column(name = "device_info", length = 200)
	private String deviceInfo;

	@Column(name = "expires_at", nullable = false)
	private LocalDateTime expiresAt;

	@Column(name = "rotated_at")
	private LocalDateTime rotatedAt;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public static RefreshToken of(Long userId, String familyId, String tokenHash, String deviceInfo,
			LocalDateTime expiresAt) {
		RefreshToken token = new RefreshToken();
		token.userId = userId;
		token.familyId = familyId;
		token.tokenHash = tokenHash;
		token.deviceInfo = deviceInfo;
		token.expiresAt = expiresAt;
		return token;
	}

	public boolean isRotated() {
		return rotatedAt != null;
	}

	/** 회전된 지 grace 이내인가(같은 토큰으로 거의 동시에 온 요청인지 가린다). */
	public boolean isRotatedWithin(Duration grace, LocalDateTime now) {
		return rotatedAt != null && rotatedAt.plus(grace).isAfter(now);
	}

	public boolean isExpiredAt(LocalDateTime now) {
		return !expiresAt.isAfter(now);
	}

}
