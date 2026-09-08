package com.calledshot.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.calledshot.global.error.BusinessException;
import com.calledshot.global.error.ErrorCode;
import com.calledshot.global.security.JwtProperties;

/**
 * Refresh 토큰 발급·회전·폐기. 토큰은 쓸 때마다 새 토큰으로 바뀌고(Rotation)
 * 이미 바뀐 옛 토큰이 다시 오면 누군가 훔쳐 쓴 것으로 보고 그 기기의 토큰 묶음을 모두 지운다.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

	private static final SecureRandom RANDOM = new SecureRandom();
	// 탭 여러 개가 같은 토큰으로 거의 동시에 재발급하거나 응답을 못 받고 다시 시도하는 경우를 봐주는 시간.
	private static final Duration REUSE_GRACE = Duration.ofSeconds(30);

	private final RefreshTokenRepository refreshTokenRepository;
	private final JwtProperties jwtProperties;
	private final Clock clock;

	public record Rotation(Long userId, String newRawToken) {
	}

	/** 새 로그인(기기)용 토큰 묶음을 시작하고 원문 토큰을 돌려준다. 원문은 쿠키로만 나가고 DB에는 남지 않는다. */
	@Transactional
	public String issue(Long userId, String deviceInfo) {
		return save(userId, UUID.randomUUID().toString(), deviceInfo);
	}

	/**
	 * 이미 회전된 토큰이 다시 오면:
	 * - 회전된 지 얼마 안 됐으면(REUSE_GRACE) 같은 사용자의 중복 요청으로 보고 거절만 한다(로그아웃시키지 않는다).
	 * - 그보다 오래됐으면 탈취로 보고 그 기기의 토큰 묶음을 지운 뒤 거절한다.
	 * 예외가 나면 기본적으로 트랜잭션 전체가 되돌려지므로 이 예외(BusinessException)에서는 되돌리지 않도록 해서
	 * 삭제가 실제로 반영되게 한다.
	 * 격리 수준을 READ COMMITTED로 두는 이유: MariaDB 기본값(REPEATABLE READ + 스냅샷 격리)에서는 동시에 같은 행을
	 * 고치려는 쪽이 오류(1020)로 실패한다. READ COMMITTED에서는 늦은 쪽이 앞 요청의 커밋을 기다렸다가 최신 값을 본다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED, noRollbackFor = BusinessException.class)
	public Rotation rotate(String rawToken) {
		LocalDateTime now = LocalDateTime.now(clock);
		RefreshToken current = refreshTokenRepository.findByTokenHash(hash(rawToken))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));
		if (current.isRotated()) {
			if (!current.isRotatedWithin(REUSE_GRACE, now)) {
				refreshTokenRepository.deleteByFamilyId(current.getFamilyId());
			}
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		if (current.isExpiredAt(now)) {
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		if (refreshTokenRepository.markRotatedIfNotYet(current.getId(), now) == 0) {
			// 같은 토큰으로 동시에 온 다른 요청이 방금 먼저 회전시켰다(유예 시간 안의 중복 요청).
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		String next = save(current.getUserId(), current.getFamilyId(), current.getDeviceInfo());
		return new Rotation(current.getUserId(), next);
	}

	/** 이 토큰이 속한 기기의 토큰 묶음만 지운다(로그아웃). 모르는 토큰이면 아무 일도 하지 않는다. */
	@Transactional
	public void revokeFamilyOf(String rawToken) {
		refreshTokenRepository.findByTokenHash(hash(rawToken))
				.ifPresent(token -> refreshTokenRepository.deleteByFamilyId(token.getFamilyId()));
	}

	/** 회원의 모든 기기 토큰을 지운다(탈퇴·비밀번호 재설정 등). */
	@Transactional
	public void revokeAll(Long userId) {
		refreshTokenRepository.deleteByUserId(userId);
	}

	public static String hash(String rawToken) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
		}
	}

	private String save(Long userId, String familyId, String deviceInfo) {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		LocalDateTime expiresAt = LocalDateTime.now(clock).plus(jwtProperties.refreshTokenTtl());
		refreshTokenRepository.save(RefreshToken.of(userId, familyId, hash(raw), deviceInfo, expiresAt));
		return raw;
	}

}
