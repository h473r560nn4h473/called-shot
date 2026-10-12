package com.calledshot.auth.social;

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

/** 회원에 연결된 소셜 계정. 회원 한 명은 제공자별로 하나씩 연결할 수 있다. */
@Getter
@Entity
@Table(name = "social_account")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private SocialProvider provider;

	@Column(name = "provider_user_id", nullable = false, length = 100)
	private String providerUserId;

	/** 제공자 쪽 연결을 끊을 때 쓰는 Refresh 토큰(ProviderTokenCipher 로 암호화한 값). 없으면 null. */
	@Column(name = "refresh_token_enc", length = 2048)
	private String refreshTokenEnc;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public static SocialAccount link(Long userId, SocialProfile profile, String refreshTokenEnc) {
		SocialAccount account = new SocialAccount();
		account.userId = userId;
		account.provider = profile.provider();
		account.providerUserId = profile.providerUserId();
		account.refreshTokenEnc = refreshTokenEnc;
		return account;
	}

	/** 점등할 때 새 토큰을 받았으면 바꿔 둔다. 구글은 처음 동의할 때만 주므로 받지 못했으면 있던 것을 둔다. */
	public void keepRefreshToken(String refreshTokenEnc) {
		if (refreshTokenEnc != null) {
			this.refreshTokenEnc = refreshTokenEnc;
		}
	}

}
