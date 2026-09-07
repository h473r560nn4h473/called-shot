package com.calledshot.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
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
	 * 재사용을 감지하면 토큰 묶음을 지운 뒤 예외를 던진다. 예외가 나면 기본적으로 트랜잭션 전체가 되돌려지므로
	 * 이 예외(BusinessException)에서는 되돌리지 않도록 해서 삭제가 실제로 반영되게 한다.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public Rotation rotate(String rawToken) {
		LocalDateTime now = LocalDateTime.now(clock);
		RefreshToken current = refreshTokenRepository.findByTokenHash(hash(rawToken))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));
		if (current.isRotated()) {
			refreshTokenRepository.deleteByFamilyId(current.getFamilyId());
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		if (current.isExpiredAt(now)) {
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		current.markRotated(now);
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
